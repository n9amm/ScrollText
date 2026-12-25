package com.example.client.compat;

import com.example.client.ScrollTextConfig;
import com.example.client.ScrollTextConfig.OpeningPosition;
import com.example.client.ScrollableTextState;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public class ScrollTextScreen extends Screen {
    private static final int CARD_HEIGHT = 50;
    private static final int CARD_GAP = 6;
    private static final int HEADER_H = 26;
    private static final int FOOTER_H = 34;
    private static final int DROPDOWN_ROW_H = 18;

    private final Screen parent;
    private final List<OptionCard> cards = new ArrayList<>();

    private DropdownWidget positionDropdown;
    private IntSliderWidget speedSlider;
    private IntSliderWidget marginSlider;
    private ToggleSwitchWidget indicatorToggle;
    private Button resetButton;
    private Button doneButton;

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int contentTop;
    private int contentBottom;
    private int scrollY;
    private int maxScrollY;

    private boolean dropdownOpen;

    private record OptionCard(String title, String description, AbstractWidget control) {
    }

    public ScrollTextScreen(Screen parent) {
        super(Component.literal("ScrollText Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.cards.clear();
        this.dropdownOpen = false;

        this.panelW = Math.min(430, this.width - 24);
        this.panelH = Math.min(296, this.height - 20);
        this.panelX = (this.width - this.panelW) / 2;
        this.panelY = (this.height - this.panelH) / 2;
        this.contentTop = this.panelY + HEADER_H + 6;
        this.contentBottom = this.panelY + this.panelH - FOOTER_H - 4;

        ScrollTextConfig config = ScrollTextConfig.get();
        int ctrlW = Math.min(148, getCardWidth() / 2 - 14);

        this.positionDropdown = new DropdownWidget(0, 0, ctrlW, 18, () -> {
            this.dropdownOpen = !this.dropdownOpen;
        });
        this.addWidget(this.positionDropdown);
        this.cards.add(new OptionCard(
                "Opening Position",
                "Choose where tall scrollable tooltips start when you first hover an item.",
                this.positionDropdown
        ));

        this.speedSlider = new IntSliderWidget(0, 0, ctrlW, 18, 5, 60, config.scrollStep, " px", value -> {
            config.scrollStep = value;
            ScrollTextConfig.save();
        });
        this.addWidget(this.speedSlider);
        this.cards.add(new OptionCard(
                "Scroll Speed",
                "How many pixels each mouse wheel step scrolls.",
                this.speedSlider
        ));

        this.marginSlider = new IntSliderWidget(0, 0, ctrlW, 18, 4, 32, config.screenMargin, " px", value -> {
            config.screenMargin = value;
            ScrollTextConfig.save();
            ScrollableTextState.reset();
        });
        this.addWidget(this.marginSlider);
        this.cards.add(new OptionCard(
                "Screen Margin",
                "Minimum gap kept from the top and bottom edges of your screen.",
                this.marginSlider
        ));

        this.indicatorToggle = new ToggleSwitchWidget(0, 0, 50, 16, config.showScrollIndicator, enabled -> {
            config.showScrollIndicator = enabled;
            ScrollTextConfig.save();
        });
        this.addWidget(this.indicatorToggle);
        this.cards.add(new OptionCard(
                "Scroll Indicator",
                "Shows up/down arrows and a scrollbar on the right edge of scrollable tooltips.",
                this.indicatorToggle
        ));

        int totalHeight = this.cards.size() * CARD_HEIGHT + (this.cards.size() - 1) * CARD_GAP;
        int visibleHeight = this.contentBottom - this.contentTop;
        this.maxScrollY = Math.max(0, totalHeight - visibleHeight);
        this.scrollY = Math.max(0, Math.min(this.scrollY, this.maxScrollY));
        updateCardPositions();

        int footerBtnY = this.panelY + this.panelH - FOOTER_H + 7;
        int centerX = this.panelX + this.panelW / 2;

        this.resetButton = this.addWidget(Button.builder(Component.literal("Reset Defaults"), button -> {
            this.dropdownOpen = false;
            config.resetDefaults();
            ScrollableTextState.reset();
            this.speedSlider.setIntValue(config.scrollStep);
            this.marginSlider.setIntValue(config.screenMargin);
            this.indicatorToggle.setEnabled(config.showScrollIndicator);
        }).bounds(centerX - 108, footerBtnY, 102, 20).build());

        this.doneButton = this.addWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(centerX + 6, footerBtnY, 102, 20)
                .build());
    }

    private int getCardWidth() {
        return this.maxScrollY > 0 ? (this.panelW - 30) : (this.panelW - 24);
    }

    private void updateCardPositions() {
        int cardX = this.panelX + 12;
        int cardW = getCardWidth();
        int ctrlW = Math.min(148, cardW / 2 - 14);

        for (int i = 0; i < this.cards.size(); i++) {
            OptionCard card = this.cards.get(i);
            int cardY = this.contentTop + i * (CARD_HEIGHT + CARD_GAP) - this.scrollY;
            int ctrlX = cardX + 10;
            int ctrlY = cardY + 23 + (18 - card.control().getHeight()) / 2;

            card.control().setX(ctrlX);
            card.control().setY(ctrlY);
            if (card.control() != this.indicatorToggle) {
                card.control().setWidth(ctrlW);
            }

            boolean inView = (cardY + CARD_HEIGHT > this.contentTop) && (cardY < this.contentBottom);
            card.control().visible = inView;
            card.control().active = inView && (ctrlY >= this.contentTop - 2) && (ctrlY + card.control().getHeight() <= this.contentBottom + 2);
        }
    }

    private int getDropdownX() {
        return this.positionDropdown.getX();
    }

    private int getDropdownW() {
        return this.positionDropdown.getWidth();
    }

    private int getDropdownH() {
        return OpeningPosition.values().length * DROPDOWN_ROW_H + 4;
    }

    private int getDropdownY() {
        int belowY = this.positionDropdown.getY() + this.positionDropdown.getHeight() + 2;
        int dropH = getDropdownH();
        if (belowY + dropH <= this.height - 6) {
            return belowY;
        }
        return Math.max(6, this.positionDropdown.getY() - dropH - 2);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        // Main window container
        graphics.fill(this.panelX - 1, this.panelY - 1, this.panelX + this.panelW + 1, this.panelY + this.panelH + 1, 0xFF2B313C);
        graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, 0xEB12151C);

        // Header bar
        graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + HEADER_H, 0xFF1A1F29);
        graphics.fill(this.panelX, this.panelY + HEADER_H, this.panelX + this.panelW, this.panelY + HEADER_H + 1, 0xFF2B313C);

        graphics.centeredText(this.font, this.title, this.panelX + this.panelW / 2, this.panelY + 9, 0xFFFFFFFF);
        String version = FabricLoader.getInstance()
                .getModContainer("scrolltext")
                .map(c -> "v" + c.getMetadata().getVersion().getFriendlyString())
                .orElse("");
        if (!version.isEmpty()) {
            int verW = this.font.width(version);
            graphics.text(this.font, version, this.panelX + this.panelW - verW - 10, this.panelY + 9, 0xFF8C96A6, false);
        }

        // Scrollable option cards
        int cardX = this.panelX + 12;
        int cardW = getCardWidth();
        int effectiveMouseX = this.dropdownOpen ? -1 : mouseX;
        int effectiveMouseY = this.dropdownOpen ? -1 : mouseY;

        graphics.enableScissor(this.panelX + 8, this.contentTop, this.panelX + this.panelW - 8, this.contentBottom);
        for (int i = 0; i < this.cards.size(); i++) {
            OptionCard card = this.cards.get(i);
            int cardY = this.contentTop + i * (CARD_HEIGHT + CARD_GAP) - this.scrollY;
            if (cardY + CARD_HEIGHT < this.contentTop || cardY > this.contentBottom) {
                continue;
            }

            graphics.fill(cardX - 1, cardY - 1, cardX + cardW + 1, cardY + CARD_HEIGHT + 1, 0xFF282E3A);
            graphics.fill(cardX, cardY, cardX + cardW, cardY + CARD_HEIGHT, 0xFF181C24);
            graphics.fill(cardX + 6, cardY + 17, cardX + cardW - 6, cardY + 18, 0xFF232834);

            graphics.text(this.font, card.title(), cardX + 10, cardY + 5, 0xFFEAEFF7, false);

            card.control().extractRenderState(graphics, effectiveMouseX, effectiveMouseY, delta);

            int descX = cardX + 10 + Math.min(148, cardW / 2 - 14) + 14;
            int descW = Math.max(40, (cardX + cardW - 10) - descX);
            List<FormattedCharSequence> lines = this.font.split(Component.literal(card.description()), descW);
            int lineY = cardY + 22;
            for (int l = 0; l < Math.min(2, lines.size()); l++) {
                graphics.text(this.font, lines.get(l), descX, lineY + l * 10, 0xFF99A3B4, false);
            }
        }
        graphics.disableScissor();

        // Scrollbar if needed
        if (this.maxScrollY > 0) {
            int trackX = this.panelX + this.panelW - 11;
            int trackTop = this.contentTop + 2;
            int trackBottom = this.contentBottom - 2;
            int trackH = trackBottom - trackTop;
            int totalH = this.cards.size() * CARD_HEIGHT + (this.cards.size() - 1) * CARD_GAP;

            graphics.fill(trackX, trackTop, trackX + 3, trackBottom, 0x33FFFFFF);
            int thumbH = Math.max(16, Math.round((float) (this.contentBottom - this.contentTop) / totalH * trackH));
            thumbH = Math.min(trackH, thumbH);
            int thumbY = trackTop + Math.round((float) this.scrollY / this.maxScrollY * (trackH - thumbH));
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xCC9AA6BA);
        }

        // Footer bar
        int footerY = this.panelY + this.panelH - FOOTER_H;
        graphics.fill(this.panelX, footerY, this.panelX + this.panelW, footerY + 1, 0xFF2B313C);
        graphics.fill(this.panelX, footerY + 1, this.panelX + this.panelW, this.panelY + this.panelH, 0xFF161A22);

        // Re-render footer buttons cleanly on top of footer fill
        this.resetButton.extractRenderState(graphics, effectiveMouseX, effectiveMouseY, delta);
        this.doneButton.extractRenderState(graphics, effectiveMouseX, effectiveMouseY, delta);

        // Dropdown overlay on its own higher stratum
        if (this.dropdownOpen && this.positionDropdown.visible) {
            graphics.nextStratum();
            int dx = getDropdownX();
            int dy = getDropdownY();
            int dw = getDropdownW();
            int dh = getDropdownH();

            graphics.fill(dx - 1, dy - 1, dx + dw + 1, dy + dh + 1, 0xFF4CAF50);
            graphics.fill(dx, dy, dx + dw, dy + dh, 0xF7151922);

            OpeningPosition current = ScrollTextConfig.get().openingPosition;
            OpeningPosition[] values = OpeningPosition.values();
            for (int i = 0; i < values.length; i++) {
                int rowY = dy + 2 + i * DROPDOWN_ROW_H;
                boolean hovered = mouseX >= dx && mouseX < dx + dw && mouseY >= rowY && mouseY < rowY + DROPDOWN_ROW_H;
                boolean selected = values[i] == current;

                if (hovered) {
                    graphics.fill(dx + 2, rowY, dx + dw - 2, rowY + DROPDOWN_ROW_H, 0xFF293245);
                } else if (selected) {
                    graphics.fill(dx + 2, rowY, dx + dw - 2, rowY + DROPDOWN_ROW_H, 0xFF1D2922);
                }

                String label = (selected ? "✓ " : "  ") + values[i].getDisplayName();
                int textColor = selected ? 0xFF66E06B : (hovered ? 0xFFFFFFFF : 0xFFD0D6E0);
                graphics.text(this.font, label, dx + 6, rowY + 5, textColor, false);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.dropdownOpen) {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                int dx = getDropdownX();
                int dy = getDropdownY();
                int dw = getDropdownW();
                int dh = getDropdownH();

                if (event.x() >= dx && event.x() < dx + dw && event.y() >= dy && event.y() < dy + dh) {
                    int idx = (int) ((event.y() - (dy + 2)) / DROPDOWN_ROW_H);
                    OpeningPosition[] values = OpeningPosition.values();
                    if (idx >= 0 && idx < values.length) {
                        ScrollTextConfig.get().openingPosition = values[idx];
                        ScrollTextConfig.save();
                        ScrollableTextState.reset();
                        this.positionDropdown.playDownSound(this.minecraft.getSoundManager());
                    }
                    this.dropdownOpen = false;
                    return true;
                }

                this.dropdownOpen = false;
                if (this.positionDropdown.isMouseOver(event.x(), event.y())) {
                    this.positionDropdown.playDownSound(this.minecraft.getSoundManager());
                    return true;
                }
            } else {
                this.dropdownOpen = false;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.maxScrollY > 0
                && mouseX >= this.panelX && mouseX <= this.panelX + this.panelW
                && mouseY >= this.contentTop && mouseY <= this.contentBottom) {
            this.dropdownOpen = false;
            this.scrollY = Math.max(0, Math.min(this.maxScrollY, this.scrollY - (int) Math.round(verticalAmount * 18)));
            updateCardPositions();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void onClose() {
        ScrollTextConfig.save();
        if (this.minecraft != null && this.minecraft.gui != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    private final class DropdownWidget extends AbstractWidget {
        private final Runnable onPress;

        DropdownWidget(int x, int y, int width, int height, Runnable onPress) {
            super(x, y, width, height, Component.empty());
            this.onPress = onPress;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();

            int border = ScrollTextScreen.this.dropdownOpen
                    ? 0xFF4CAF50
                    : (this.isHovered() ? 0xFF5A657A : 0xFF394150);
            int bg = this.isHovered() ? 0xFF262D3B : 0xFF1F2430;

            graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, border);
            graphics.fill(x, y, x + w, y + h, bg);

            String valueText = ScrollTextConfig.get().openingPosition.getDisplayName();
            String arrow = ScrollTextScreen.this.dropdownOpen ? "▲" : "▼";
            int arrowW = ScrollTextScreen.this.font.width(arrow);

            graphics.enableScissor(x + 4, y, x + w - arrowW - 8, y + h);
            graphics.text(ScrollTextScreen.this.font, valueText, x + 6, y + (h - 8) / 2, 0xFFFFFFFF, false);
            graphics.disableScissor();

            graphics.text(ScrollTextScreen.this.font, arrow, x + w - arrowW - 6, y + (h - 8) / 2, 0xFF9AA4B5, false);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            this.onPress.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    private final class IntSliderWidget extends AbstractWidget {
        private final int min;
        private final int max;
        private final String suffix;
        private final IntConsumer onChanged;
        private int currentValue;

        IntSliderWidget(int x, int y, int width, int height, int min, int max, int initialValue, String suffix, IntConsumer onChanged) {
            super(x, y, width, height, Component.empty());
            this.min = min;
            this.max = max;
            this.suffix = suffix;
            this.onChanged = onChanged;
            this.currentValue = Math.max(min, Math.min(max, initialValue));
        }

        void setIntValue(int value) {
            this.currentValue = Math.max(this.min, Math.min(this.max, value));
        }

        private void updateFromMouseX(double mouseX) {
            int usableW = Math.max(1, this.getWidth() - 8);
            double ratio = Math.max(0.0, Math.min(1.0, (mouseX - (this.getX() + 4)) / usableW));
            int next = this.min + (int) Math.round(ratio * (this.max - this.min));
            if (next != this.currentValue) {
                this.currentValue = next;
                this.onChanged.accept(next);
            }
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();

            int border = this.isHovered() ? 0xFF5A657A : 0xFF394150;
            graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, border);
            graphics.fill(x, y, x + w, y + h, 0xFF1A1E28);

            double ratio = (double) (this.currentValue - this.min) / Math.max(1, this.max - this.min);
            int fillW = (int) Math.round(ratio * w);
            if (fillW > 0) {
                graphics.fill(x, y, x + fillW, y + h, 0x554CAF50);
            }

            int handleX = x + 2 + (int) Math.round(ratio * Math.max(0, w - 8));
            graphics.fill(handleX, y + 1, handleX + 4, y + h - 1, this.isHovered() ? 0xFF7BE880 : 0xFF4CAF50);

            String label = this.currentValue + this.suffix;
            int labelW = ScrollTextScreen.this.font.width(label);
            graphics.text(ScrollTextScreen.this.font, label, x + (w - labelW) / 2, y + (h - 8) / 2, 0xFFFFFFFF, true);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            updateFromMouseX(event.x());
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy) {
            updateFromMouseX(event.x());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    private final class ToggleSwitchWidget extends AbstractWidget {
        private final java.util.function.Consumer<Boolean> onChanged;
        private boolean enabled;

        ToggleSwitchWidget(int x, int y, int width, int height, boolean initial, java.util.function.Consumer<Boolean> onChanged) {
            super(x, y, width, height, Component.empty());
            this.enabled = initial;
            this.onChanged = onChanged;
        }

        void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();

            int border = this.isHovered() ? 0xFF5A657A : 0xFF394150;
            int trackBg = this.enabled ? 0xFF1F3824 : 0xFF1B1F29;

            graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, border);
            graphics.fill(x, y, x + w, y + h, trackBg);

            int thumbW = 12;
            int thumbX = this.enabled ? (x + w - thumbW - 2) : (x + 2);
            int thumbColor = this.enabled ? 0xFF4CAF50 : 0xFF6B7485;
            graphics.fill(thumbX, y + 2, thumbX + thumbW, y + h - 2, thumbColor);

            String stateText = this.enabled ? "ON" : "OFF";
            int textColor = this.enabled ? 0xFF7CE880 : 0xFFA0A8B8;
            graphics.text(ScrollTextScreen.this.font, stateText, x + w + 8, y + (h - 8) / 2, textColor, false);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            this.enabled = !this.enabled;
            this.onChanged.accept(this.enabled);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }
}