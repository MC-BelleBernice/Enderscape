package net.bunten.enderscape.block;

import net.bunten.enderscape.Enderscape;
import net.bunten.enderscape.registry.EnderscapeBlockEntities;
import net.bunten.enderscape.registry.EnderscapeCriteria;
import net.bunten.enderscape.registry.EnderscapeMagniaRadioSongs;
import net.bunten.enderscape.registry.EnderscapeRegistries;
import net.bunten.enderscape.sound.MagniaRadioSong;
import net.bunten.enderscape.sound.MagniaRadioSongPlayer;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static net.bunten.enderscape.block.state.StateProperties.IS_PLAYING;

public class MagniaRadioBlockEntity extends BlockEntity {
    private static final UniformInt INITIAL_TICKS_UNTIL_SONG_RANGE_IN_SECONDS = UniformInt.of(3, 6);
    private static final UniformInt REPEAT_TICKS_UNTIL_SONG_RANGE_IN_SECONDS = UniformInt.of(30, 240);

    public static final String MAGNIA_RADIO_SONG_TAG_ID = "MagniaRadioSong";
    public static final String LAST_MAGNIA_RADIO_SONG_TAG_ID = "LastMagniaRadioSong";
    public static final String TICKS_SINCE_SONG_STARTED_TAG_ID = "ticks_since_song_started";
    public static final String TICKS_UNTIL_SONG_TAG_ID = "ticks_until_song";

    private Optional<Holder<MagniaRadioSong>> lastSong = Optional.empty();
    private Optional<Holder<MagniaRadioSong>> currentSong = Optional.empty();

    private long ticksUntilSong = -1L;

    private final MagniaRadioSongPlayer player = new MagniaRadioSongPlayer(this::onSongChanged, getBlockPos());

    public MagniaRadioBlockEntity(BlockPos pos, BlockState state) {
        super(EnderscapeBlockEntities.MAGNIA_RADIO.get(), pos, state);
        resetTicksUntilSong(false);
    }

    public void resetTicksUntilSong(boolean finishedSong) {
        if (hasLevel()) {
            UniformInt range = finishedSong ? REPEAT_TICKS_UNTIL_SONG_RANGE_IN_SECONDS : INITIAL_TICKS_UNTIL_SONG_RANGE_IN_SECONDS;
            ticksUntilSong = range.sample(getLevel().getRandom()) * 20L;
        }
    }

    public Optional<Holder<MagniaRadioSong>> getLastSong() {
        return lastSong;
    }

    public MagniaRadioSongPlayer getSongPlayer() {
        return player;
    }

    public void onSongChanged() {
        if (level != null) {
            level.updateNeighborsAt(getBlockPos(), getBlockState().getBlock());
        }
        setChanged();
    }

    public static void playAmbientSound(Level level, BlockPos pos) {
        level.levelEvent(null, -624641, pos, 0);
    }

    public static boolean tryPlaySong(MagniaRadioBlockEntity entity, Level level, BlockPos pos) {
        return playSong(entity, level, pos, () -> {
            Registry<MagniaRadioSong> songs = level.registryAccess().registryOrThrow(EnderscapeRegistries.MAGNIA_RADIO_SONG);
            // Empty permitted_biomes = all biomes; empty exclusive_signal = any redstone strength (3.0.7 Optionals).
            Predicate<MagniaRadioSong> biomeFilter = song -> song.permittedBiomes().isEmpty() || level.getBiome(pos).is(song.permittedBiomes().get());
            Predicate<MagniaRadioSong> powerFilter = MagniaRadioBlock.isPowered(entity.getBlockState()) ? getExclusiveFilter(level, pos) : getRandomFilter(entity);
            List<MagniaRadioSong> candidates = songs.stream().filter(biomeFilter.and(powerFilter)).toList();

            return pickSong(entity, candidates, songs, level.getRandom());
        });
    }

    private static Predicate<MagniaRadioSong> getExclusiveFilter(Level level, BlockPos pos) {
        return song -> song.exclusiveSignal().isEmpty() || song.exclusiveSignal().get() == level.getBestNeighborSignal(pos);
    }

    private static Predicate<MagniaRadioSong> getRandomFilter(MagniaRadioBlockEntity entity) {
        return song -> !song.equals(entity.getLastSong().map(Holder::value).orElse(null));
    }

    private static boolean playSong(MagniaRadioBlockEntity entity, Level level, BlockPos pos, Supplier<Optional<Holder<MagniaRadioSong>>> songSupplier) {
        BlockState state = level.getBlockState(pos);

        if (state.hasProperty(IS_PLAYING) && !state.getValue(IS_PLAYING)) {
            if (!level.isClientSide()) {
                Optional<Holder<MagniaRadioSong>> song = songSupplier.get();

                entity.setSong(song);
                level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(null, state));

                song.ifPresent(holder -> {
                    Optional<ResourceKey<MagniaRadioSong>> optional = holder.unwrapKey();
                    optional.ifPresent(key -> {
                        level.players().stream()
                                .filter(player -> player.level().dimensionType() == level.dimensionType() && player.distanceToSqr(pos.getCenter()) < 32 * 32)
                                .filter(ServerPlayer.class::isInstance)
                                .map(ServerPlayer.class::cast)
                                .forEach(player -> EnderscapeCriteria.HEAR_MAGNIA_RADIO_SONG.trigger(
                                        player,
                                        new GlobalPos(player.level().dimension(), player.getOnPos()),
                                        optional.get()
                                ));
                    });
                });
            }
            return true;
        }

        return false;
    }

    private static Optional<Holder<MagniaRadioSong>> pickSong(MagniaRadioBlockEntity entity, List<MagniaRadioSong> candidates, Registry<MagniaRadioSong> songs, RandomSource random) {
        if (candidates.isEmpty()) {
            return entity.lastSong.or(() -> Optional.of(songs.getHolderOrThrow(EnderscapeMagniaRadioSongs.FALLBACK)));
        }
        return Optional.of(songs.wrapAsHolder(candidates.get(random.nextInt(candidates.size()))));
    }

    public static InteractionResult tryStopPlaying(Level level, BlockPos pos, @Nullable Player player) {
        BlockState state = level.getBlockState(pos);
        if (state.hasProperty(IS_PLAYING) && state.getValue(IS_PLAYING)) {
            if (!level.isClientSide()) {
                if (level.getBlockEntity(pos) instanceof MagniaRadioBlockEntity entity) {
                    entity.setSong(Optional.empty());
                    level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, state));
                }
            }

            return InteractionResult.SUCCESS;
        } else {
            return InteractionResult.PASS;
        }
    }

    public void setSong(Optional<Holder<MagniaRadioSong>> song) {
        notifySongChanged(song.isPresent());
        currentSong = song;

        if (level != null) {
            if (song.isPresent()) {
                player.play(level, song.get());
                if (!song.get().is(EnderscapeMagniaRadioSongs.FALLBACK)) {
                    lastSong = song;
                }
            } else {
                player.stop(level, getBlockState(), true);
                ticksUntilSong = 0L;
            }
        }
    }

    private void notifySongChanged(boolean value) {
        if (level != null) {
            level.setBlock(getBlockPos(), getBlockState().setValue(IS_PLAYING, value), 2);
            level.gameEvent(GameEvent.BLOCK_CHANGE, getBlockPos(), GameEvent.Context.of(getBlockState()));
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MagniaRadioBlockEntity entity) {
        if (entity.ticksUntilSong < 0) entity.resetTicksUntilSong(false);

        if (MagniaRadioBlock.isPlaying(state)) {
            MagniaRadioSongPlayer player = entity.getSongPlayer();
            boolean wasPlaying = player.isPlaying();

            player.tick(level, state);

            if (wasPlaying && !player.isPlaying()) {
                entity.resetTicksUntilSong(true);
            }
        } else {
            if (entity.ticksUntilSong-- <= 0L) {
                tryPlaySong(entity, level, pos);
            } else if (level.getRandom().nextInt(3200) == 0) {
                playAmbientSound(level, pos);
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);

        if (tag.contains(MAGNIA_RADIO_SONG_TAG_ID, 10)) {
            Optional<Holder<MagniaRadioSong>> holder = MagniaRadioSong.CODEC.parse(provider.createSerializationContext(NbtOps.INSTANCE), tag.getCompound(MAGNIA_RADIO_SONG_TAG_ID)).resultOrPartial(string -> Enderscape.LOGGER.error("Tried to load invalid Magnia Radio Song: '{}'", string));
            if (holder.isPresent()) {
                if (level != null && currentSong.isPresent() && !currentSong.get().equals(holder.get())) {
                    player.stop(level, getBlockState(), true);
                }
                currentSong = Optional.of(holder.get());
            }
        }

        if (tag.contains(LAST_MAGNIA_RADIO_SONG_TAG_ID, 10)) {
            Optional<Holder<MagniaRadioSong>> holder = MagniaRadioSong.CODEC.parse(provider.createSerializationContext(NbtOps.INSTANCE), tag.getCompound(LAST_MAGNIA_RADIO_SONG_TAG_ID)).resultOrPartial(string -> Enderscape.LOGGER.error("Tried to load invalid Magnia Radio Song: '{}'", string));
            holder.ifPresent(value -> lastSong = Optional.of(value));
        }

        if (tag.contains(TICKS_SINCE_SONG_STARTED_TAG_ID)) {
            currentSong.ifPresent(song -> player.setSongWithoutPlaying(song, tag.getLong(TICKS_SINCE_SONG_STARTED_TAG_ID)));
        }

        if (tag.contains(TICKS_UNTIL_SONG_TAG_ID)) {
            ticksUntilSong = tag.getLong(TICKS_UNTIL_SONG_TAG_ID);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);

        currentSong.ifPresent(holder -> tag.put(MAGNIA_RADIO_SONG_TAG_ID, MagniaRadioSong.CODEC.encodeStart(provider.createSerializationContext(NbtOps.INSTANCE), holder).getOrThrow()));
        lastSong.ifPresent(holder -> tag.put(LAST_MAGNIA_RADIO_SONG_TAG_ID, MagniaRadioSong.CODEC.encodeStart(provider.createSerializationContext(NbtOps.INSTANCE), holder).getOrThrow()));

        if (player.getSong() != null) {
            tag.putLong(TICKS_SINCE_SONG_STARTED_TAG_ID, player.getTicksSinceSongStarted());
        }

        tag.putLong(TICKS_UNTIL_SONG_TAG_ID, ticksUntilSong);
    }
}
