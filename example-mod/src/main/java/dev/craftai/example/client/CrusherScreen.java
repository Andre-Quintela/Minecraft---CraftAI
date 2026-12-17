package dev.craftai.example.client;

import dev.craftai.example.menu.CrusherMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Tela do triturador desenhada só com retângulos (sem textura): slots, seta de progresso e barra de energia. */
public class CrusherScreen extends AbstractContainerScreen<CrusherMenu> {
    private static final int PANEL = 0xFFC6C6C6;
    private static final int SLOT = 0xFF8B8B8B;
    private static final int DARK = 0xFF373737;

    public CrusherScreen(CrusherMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, DARK);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, SLOT);
        }
        int max = Math.max(1, menu.data(CrusherMenu.DATA_MAX_PROGRESS));
        int arrow = 24 * menu.data(CrusherMenu.DATA_PROGRESS) / max;
        g.fill(x + 79, y + 41, x + 103, y + 45, DARK);
        g.fill(x + 79, y + 41, x + 79 + arrow, y + 45, 0xFFFFFFFF);
        int cap = Math.max(1, menu.data(CrusherMenu.DATA_CAPACITY));
        int bar = 52 * menu.data(CrusherMenu.DATA_ENERGY) / cap;
        g.fill(x + 10, y + 17, x + 20, y + 69, DARK);
        g.fill(x + 10, y + 69 - bar, x + 20, y + 69, 0xFFD03030);
    }
}
