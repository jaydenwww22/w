package dev.killsound;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private static final int W = 340, H = 220, SIDE = 90;
    private static final String[] TABS = {"Kill-Sounds", "Grafik", "Tasten"};
    private static int tab;

    private final Screen parent;
    private KeyMapping waiting;

    public MenuScreen(Screen parent) {
        super(Component.literal("Jaden Styles"));
        this.parent = parent;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    private Button button(String label, int x, int y, int w, Button.OnPress action) {
        return addRenderableWidget(Button.builder(Component.literal(label), action).bounds(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            button((tab == n ? "§d§l" : "§7") + TABS[n], left() + 8, top() + 40 + n * 24, SIDE - 16, b -> {
                tab = n;
                waiting = null;
                rebuildWidgets();
            });
        }
        button("Fertig", left() + 8, top() + H - 28, SIDE - 16, b -> onClose());

        int x = left() + SIDE + 12, y = top() + 36, w = W - SIDE - 24;
        if (tab == 0) sounds(x, y, w);
        else if (tab == 1) graphics(x, y, w);
        else keys(x, y, w);
    }

    private void sounds(int x, int y, int w) {
        Config c = KillSoundMod.config;
        button(c.enabled ? "§aKill-Sound: AN" : "§cKill-Sound: AUS", x, y, 100, b -> {
            c.enabled = !c.enabled;
            rebuildWidgets();
        });
        addRenderableWidget(new AbstractSliderButton(x + 104, y, w - 104, 20, Component.empty(), c.volume) {
            {
                updateMessage();
            }

            @Override
            protected void updateMessage() {
                setMessage(Component.literal("Lautstärke: " + Math.round(value * 100) + " %"));
            }

            @Override
            protected void applyValue() {
                c.volume = (float) value;
            }
        });
        for (int i = 0; i < KillSoundMod.SOUNDS.length; i++) {
            final int n = i;
            boolean on = Math.floorMod(c.sound, KillSoundMod.SOUNDS.length) == n;
            int row = y + 24 + n * 22;
            button((on ? "§d✔ " : "§7") + KillSoundMod.SOUNDS[n].name(), x, row, w - 54, b -> {
                c.sound = n;
                rebuildWidgets();
            });
            button("▶ Test", x + w - 50, row, 50, b -> {
                int old = c.sound;
                c.sound = n;
                KillSoundMod.play();
                c.sound = old;
            });
        }
    }

    private void graphics(int x, int y, int w) {
        button(NormalMode.active() ? "§aNormal-Modus: AN" : "§cNormal-Modus: AUS", x, y, w, b -> {
            NormalMode.toggle(minecraft);
            rebuildWidgets();
        });
    }

    private void keys(int x, int y, int w) {
        keyButton("Menü", KillSoundMod.menuKey, x, y, w);
        keyButton("Normal-Modus", KillSoundMod.normalKey, x, y + 24, w);
    }

    private void keyButton(String name, KeyMapping key, int x, int y, int w) {
        String value = waiting == key ? "§e> Taste drücken <" : key.getTranslatedKeyMessage().getString();
        button(name + ": " + value, x, y, w, b -> {
            waiting = key;
            rebuildWidgets();
        });
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (waiting == null) return super.keyPressed(event);
        if (!event.isEscape()) {
            waiting.setKey(InputConstants.getKey(event));
            KeyMapping.resetMapping();
            minecraft.options.save();
        }
        waiting = null;
        rebuildWidgets();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.renderBackground(g, mouseX, mouseY, delta);
        int x = left(), y = top();
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF8B5CF6);
        g.fill(x, y, x + W, y + H, 0xFF120D1F);
        g.fill(x, y, x + SIDE, y + H, 0xFF1D1533);
        g.fill(x + SIDE, y + 26, x + W, y + 27, 0xFF8B5CF6);
        g.drawCenteredString(font, "§d§lJADEN", x + SIDE / 2, y + 8, 0xFFFFFFFF);
        g.drawCenteredString(font, "§f§lSTYLES", x + SIDE / 2, y + 20, 0xFFFFFFFF);
        g.drawString(font, "§l" + TABS[tab], x + SIDE + 12, y + 10, 0xFFE9D5FF);
    }

    @Override
    public void onClose() {
        KillSoundMod.config.save();
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
