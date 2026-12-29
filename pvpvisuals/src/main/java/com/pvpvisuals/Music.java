package com.pvpvisuals;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.openal.AL10;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.libc.LibCStdlib;

import java.io.IOException;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Плеер своих треков .ogg из папки config/pvpvisuals/music. */
public final class Music {
    public static final List<Path> TRACKS = new ArrayList<>();
    public static int current = -1;
    public static boolean paused = false;
    public static String status = "";
    private static int source = 0, buffer = 0, volume = 6, request = 0;

    private Music() {
    }

    public static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("pvpvisuals").resolve("music");
    }

    public static void scan() {
        stop();
        TRACKS.clear();
        try {
            Files.createDirectories(folder());
            try (var files = Files.list(folder())) {
                files.filter(f -> f.toString().toLowerCase().endsWith(".ogg")).sorted().forEach(TRACKS::add);
            }
        } catch (IOException e) {
            status = "Не удалось открыть папку";
        }
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            // трек закончился — включаем следующий
            if (source != 0 && !paused && AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) == AL10.AL_STOPPED) {
                next();
            }
        });
    }

    public static void play(int index) {
        if (TRACKS.isEmpty()) return;
        stop();
        current = Math.floorMod(index, TRACKS.size());
        int my = request;
        String file = TRACKS.get(current).toAbsolutePath().toString();
        status = "Загрузка...";
        Thread loader = new Thread(() -> decode(file, my), "pvp-music");
        loader.setDaemon(true);
        loader.start();
    }

    private static void decode(String file, int my) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer channels = stack.mallocInt(1), rate = stack.mallocInt(1);
            ShortBuffer pcm = STBVorbis.stb_vorbis_decode_filename(file, channels, rate);
            if (pcm == null) {
                MinecraftClient.getInstance().execute(() -> status = "Не получилось прочитать файл");
                return;
            }
            int ch = channels.get(0), hz = rate.get(0);
            MinecraftClient.getInstance().execute(() -> {
                if (my == request) {
                    buffer = AL10.alGenBuffers();
                    AL10.alBufferData(buffer, ch == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16, pcm, hz);
                    source = AL10.alGenSources();
                    AL10.alSourcei(source, AL10.AL_BUFFER, buffer);
                    // звук не зависит от положения игрока
                    AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
                    AL10.alSourcef(source, AL10.AL_GAIN, volume / 10f);
                    AL10.alSourcePlay(source);
                    status = "";
                }
                LibCStdlib.free(pcm);
            });
        }
    }

    public static void next() {
        play(current + 1);
    }

    public static void toggle() {
        if (source == 0) {
            play(Math.max(0, current));
            return;
        }
        paused = !paused;
        if (paused) AL10.alSourcePause(source);
        else AL10.alSourcePlay(source);
    }

    public static void stop() {
        request++;
        paused = false;
        if (source != 0) {
            AL10.alSourceStop(source);
            AL10.alDeleteSources(source);
            AL10.alDeleteBuffers(buffer);
            source = 0;
            buffer = 0;
        }
    }

    public static int volume() {
        return volume;
    }

    public static void addVolume(int step) {
        volume = Math.max(0, Math.min(10, volume + step));
        if (source != 0) AL10.alSourcef(source, AL10.AL_GAIN, volume / 10f);
    }
}
