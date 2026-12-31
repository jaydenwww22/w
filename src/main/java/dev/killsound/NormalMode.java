package dev.killsound;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Setzt Damage-Tilt, Partikel und Helligkeit auf normal und stellt sie wieder zurück. */
public class NormalMode {
    private static final Path BACKUP = FabricLoader.getInstance().getConfigDir().resolve("jadenstyles-normal.properties");
    private static final String[] SWITCHES = {"particles", "rainSplash", "blockBreak", "blockBreaking"};

    public static boolean active() {
        return Files.exists(BACKUP);
    }

    public static void toggle(Minecraft client) {
        try {
            boolean wasActive = active();
            if (wasActive) restore(client.options);
            else apply(client.options);
            client.options.save();
            message(client, wasActive ? "Normal-Modus AUS" : "Normal-Modus AN");
        } catch (IOException | ReflectiveOperationException | RuntimeException e) {
            e.printStackTrace();
            message(client, "Normal-Modus: Fehler, siehe Log");
        }
    }

    private static void message(Minecraft client, String text) {
        if (client.player != null) client.player.displayClientMessage(Component.literal(text), true);
    }

    private static void apply(Options o) throws IOException, ReflectiveOperationException {
        Properties p = new Properties();
        p.setProperty("damageTilt", String.valueOf(o.damageTiltStrength().get()));
        p.setProperty("partikel", o.particles().get().name());
        p.setProperty("helligkeit", String.valueOf(o.gamma().get()));
        Object[] sodium = sodium();
        if (sodium != null) {
            for (String s : SWITCHES) p.setProperty("sodium." + s, String.valueOf(field(sodium[1], s).getBoolean(sodium[1])));
            List<String> off = new ArrayList<>();
            others(sodium[1]).forEach((key, on) -> {
                if (!on) off.add(key.toString());
            });
            p.setProperty("sodium.aus", String.join(",", off));
        }
        try (Writer w = Files.newBufferedWriter(BACKUP)) {
            p.store(w, "Eigene Einstellungen");
        }
        o.damageTiltStrength().set(1.0);
        o.particles().set(ParticleStatus.ALL);
        o.gamma().set(0.5);
        if (sodium != null) {
            for (String s : SWITCHES) field(sodium[1], s).setBoolean(sodium[1], true);
            others(sodium[1]).replaceAll((key, on) -> true);
            write(sodium[0]);
        }
    }

    private static void restore(Options o) throws IOException, ReflectiveOperationException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(BACKUP)) {
            p.load(r);
        }
        o.damageTiltStrength().set(Double.parseDouble(p.getProperty("damageTilt")));
        o.particles().set(ParticleStatus.valueOf(p.getProperty("partikel")));
        o.gamma().set(Double.parseDouble(p.getProperty("helligkeit")));
        Object[] sodium = sodium();
        if (sodium != null && p.getProperty("sodium.particles") != null) {
            for (String s : SWITCHES)
                field(sodium[1], s).setBoolean(sodium[1], Boolean.parseBoolean(p.getProperty("sodium." + s)));
            List<String> off = List.of(p.getProperty("sodium.aus", "").split(","));
            others(sodium[1]).replaceAll((key, on) -> !off.contains(key.toString()));
            write(sodium[0]);
        }
        Files.delete(BACKUP);
    }

    /** Sodium Extra ist optional: {Optionen, Partikel-Einstellungen} oder null. */
    private static Object[] sodium() throws ReflectiveOperationException {
        if (!FabricLoader.getInstance().isModLoaded("sodium-extra")) return null;
        Object options = Class.forName("me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod")
                .getMethod("options").invoke(null);
        return new Object[]{options, field(options, "particleSettings").get(options)};
    }

    private static java.lang.reflect.Field field(Object o, String name) throws ReflectiveOperationException {
        return o.getClass().getField(name);
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, Boolean> others(Object particles) throws ReflectiveOperationException {
        return (Map<Object, Boolean>) field(particles, "otherMap").get(particles);
    }

    private static void write(Object options) throws ReflectiveOperationException {
        options.getClass().getMethod("writeChanges").invoke(options);
    }
}
