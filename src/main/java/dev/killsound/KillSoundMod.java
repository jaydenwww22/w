package dev.killsound;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class KillSoundMod implements ClientModInitializer {
    public static Config config;

    public record Choice(String name, SoundEvent event) {}

    public static final Choice[] SOUNDS = {
            choice("Haircut", "killsound", "haircut"),
            choice("Nice Hairs", "killsound", "nicehairs"),
            choice("Level-Up", "minecraft", "entity.player.levelup"),
            choice("Amboss", "minecraft", "block.anvil.land"),
            choice("Villager", "minecraft", "entity.villager.yes"),
            choice("Ziegenhorn", "minecraft", "item.goat_horn.sound.0"),
            choice("Donner", "minecraft", "entity.lightning_bolt.thunder"),
    };

    private static Choice choice(String name, String namespace, String path) {
        return new Choice(name, SoundEvent.createVariableRangeEvent(
                Identifier.fromNamespaceAndPath(namespace, path)));
    }

    public static Choice selected() {
        return SOUNDS[Math.floorMod(config.sound, SOUNDS.length)];
    }

    // So lange nach deinem letzten Schlag zählt ein Tod als dein Kill
    private static final int HIT_WINDOW = 100; // Ticks = 5 Sekunden

    private final Map<UUID, Integer> hits = new HashMap<>();
    // Schon behandelte Tode, damit kein Sound doppelt kommt
    private final Map<UUID, Integer> done = new HashMap<>();
    private int tick;

    public static KeyMapping menuKey, normalKey;

    @Override
    public void onInitializeClient() {
        config = Config.load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("killsound", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.killsound.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        normalKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.killsound.normal", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, category));

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() && entity instanceof Player target && target != player) {
                hits.put(target.getUUID(), tick);
            }
            return InteractionResult.PASS;
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) onChat(message);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) client.setScreen(new MenuScreen(null));
            while (normalKey.consumeClick()) NormalMode.toggle(client);
            onTick(client);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            hits.clear();
            done.clear();
        });
    }

    /** Vanilla-Todesmeldung: erstes Argument = Opfer, zweites = Killer. */
    private void onChat(Component message) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.getConnection() == null) return;
        if (!(message.getContents() instanceof TranslatableContents text)) return;
        if (!text.getKey().startsWith("death.")) return;
        Object[] args = text.getArgs();
        if (args.length < 2) return;

        String victim = name(args[0]);
        String killer = name(args[1]);
        var info = client.getConnection().getPlayerInfo(victim);
        if (info == null) return; // Opfer ist kein Spieler

        UUID id = info.getProfile().id();
        if (done.containsKey(id)) return;
        done.put(id, tick);
        hits.remove(id);

        String me = client.player.getName().getString();
        if (!victim.equals(me) && killer.equals(client.player.getDisplayName().getString())
                || !victim.equals(me) && killer.equals(me)) {
            playKill();
        }
    }

    private static String name(Object arg) {
        return arg instanceof Component c ? c.getString() : String.valueOf(arg);
    }

    /** Ersatz für Server mit eigenen Todesmeldungen: Du hast ihn geschlagen und er stirbt kurz darauf. */
    private void onTick(Minecraft client) {
        tick++;
        done.values().removeIf(t -> tick - t > 60);
        hits.values().removeIf(t -> tick - t > HIT_WINDOW);
        if (client.level == null || client.player == null) return;

        for (Player p : client.level.players()) {
            UUID id = p.getUUID();
            if (p != client.player && hits.containsKey(id) && p.isDeadOrDying()) {
                hits.remove(id);
                if (!done.containsKey(id)) {
                    done.put(id, tick);
                    playKill();
                }
            }
        }
    }

    private void playKill() {
        if (config.enabled) play();
    }

    public static void play() {
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(selected().event(), 1.0f, config.volume));
    }
}
