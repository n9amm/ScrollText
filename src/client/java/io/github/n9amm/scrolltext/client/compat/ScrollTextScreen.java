package io.github.n9amm.scrolltext.client.compat;

import io.github.n9amm.scrolltext.client.ScrollTextClient;
import io.github.n9amm.scrolltext.client.ScrollTextConfig;
import io.github.n9amm.scrolltext.client.ScrollTextConfig.IndicatorColor;
import io.github.n9amm.scrolltext.client.ScrollTextConfig.IndicatorStyle;
import io.github.n9amm.scrolltext.client.ScrollTextConfig.OpeningPosition;
import io.github.n9amm.scrolltext.client.ScrollTextConfig.ResetMode;
import io.github.n9amm.scrolltext.client.ScrollTextUpdateChecker;
import io.github.n9amm.scrolltext.client.ScrollableTextState;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public class ScrollTextScreen extends Screen {
    private static final int CARD_HEIGHT = 48;
    private static final int CARD_GAP = 5;
    private static final int HEADER_H = 26;
    private static final int SEARCH_ROW_H = 28;
    private static final int FOOTER_H = 34;
    private static final int DROPDOWN_ROW_H = 18;
    private static final int CAT_ROW_H = 22;
    private static final int CAT_ROW_GAP = 2;

    private static final int PICKER_W = 226;
    private static final int PICKER_H = 154;
    private static final int SQ_W = 120;
    private static final int SQ_H = 96;
    private static final int HUE_W = 14;
    private static final int HUE_H = 96;

    private enum Category {
        GENERAL("General"),
        SCROLLING("Scrolling"),
        LAYOUT("Layout"),
        THEME_STYLE("Theme & Style"),
        CONTROLS("Controls"),
        ALL("All Settings");

        final String label;

        Category(String label) {
            this.label = label;
        }
    }

    private record OptionCard(Category category, String title, String description, AbstractWidget control) {
    }

    private final Screen parent;
    private final List<OptionCard> allCards = new ArrayList<>();
    private final List<OptionCard> visibleCards = new ArrayList<>();

    private Category selectedCategory = Category.GENERAL;
    private String searchQuery = "";

    private EditBox searchBox;
    private ClearSearchButton clearSearchButton;

    private ToggleSwitchWidget enabledToggle;
    private DropdownWidget<OpeningPosition> positionDropdown;
    private IntSliderWidget speedSlider;
    private ToggleSwitchWidget smoothToggle;
    private ToggleSwitchWidget invertToggle;
    private ToggleSwitchWidget fastShiftToggle;
    private ToggleSwitchWidget keyboardToggle;
    private ToggleSwitchWidget stickyToggle;
    private ToggleSwitchWidget sideMarginToggle;
    private IntSliderWidget marginSlider;
    private DropdownWidget<ResetMode> resetModeDropdown;
    private ToggleSwitchWidget indicatorToggle;
    private DropdownWidget<IndicatorStyle> indicatorStyleDropdown;
    private ColorSwatchWidget colorSwatchWidget;
    private DropdownWidget<IndicatorColor> indicatorColorDropdown;
    private ToggleSwitchWidget edgeFadeToggle;
    private ToggleSwitchWidget scrollHintToggle;
    private ToggleSwitchWidget updateCheckToggle;

    private Button resetButton;
    private Button doneButton;

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int sidebarX;
    private int sidebarW;
    private int cardsAreaX;
    private int cardsAreaW;
    private int contentTop;
    private int contentBottom;
    private int scrollY;
    private int maxScrollY;

    private DropdownWidget<?> activeDropdown;
    private KeyMapping listeningKey;

    private boolean colorPickerOpen;
    private boolean draggingPickerSquare;
    private boolean draggingHueBar;
    private float pickerHue;
    private float pickerSat;
    private float pickerVal;

    public ScrollTextScreen(Screen parent) {
        super(Component.literal("ScrollText Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.allCards.clear();
        this.visibleCards.clear();
        this.activeDropdown = null;
        this.colorPickerOpen = false;
        this.draggingPickerSquare = false;
        this.draggingHueBar = false;

        this.panelW = Math.min(540, this.width - 24);
        this.panelH = Math.min(332, this.height - 20);
        this.panelX = (this.width - this.panelW) / 2;
        this.panelY = (this.height - this.panelH) / 2;
        this.contentTop = this.panelY + HEADER_H + SEARCH_ROW_H;
        this.contentBottom = this.panelY + this.panelH - FOOTER_H - 4;

        this.sidebarW = Math.min(126, Math.max(96, this.panelW / 4));
        this.sidebarX = this.panelX + 8;
        this.cardsAreaX = this.sidebarX + this.sidebarW + 8;
        this.cardsAreaW = (this.panelX + this.panelW - 8) - this.cardsAreaX;

        int searchX = this.panelX + 8;
        int searchY = this.panelY + HEADER_H + 5;
        int clearW = 18;
        int searchW = this.panelW - 16 - clearW - 4;

        this.searchBox = this.addWidget(new EditBox(this.font, searchX, searchY, searchW, 18, Component.literal("Search settings")));
        this.searchBox.setMaxLength(64);
        this.searchBox.setHint(Component.literal("Search all settings..."));
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setResponder(query -> {
            String next = query == null ? "" : query;
            if (!next.equals(this.searchQuery)) {
                this.searchQuery = next;
                this.activeDropdown = null;
                this.scrollY = 0;
                if (!this.searchQuery.isBlank()) {
                    this.selectedCategory = Category.ALL;
                }
                rebuildFilteredCards();
            }
        });

        this.clearSearchButton = this.addWidget(new ClearSearchButton(searchX + searchW + 4, searchY, clearW, 18));

        ScrollTextConfig config = ScrollTextConfig.get();
        int ctrlW = getControlWidth();

        // General
        this.enabledToggle = addToggleCard(
                Category.GENERAL,
                "Mod Enabled",
                "Master switch to enable or disable ScrollText without uninstalling.",
                config.enabled,
                v -> { config.enabled = v; ScrollTextConfig.save(); ScrollableTextState.reset(); }
        );

        this.positionDropdown = addDropdownCard(
                Category.GENERAL,
                "Opening Position",
                "Where tall scrollable tooltips start when you first hover an item.",
                ctrlW,
                OpeningPosition.values(),
                () -> config.openingPosition,
                v -> { config.openingPosition = v; ScrollTextConfig.save(); ScrollableTextState.reset(); },
                null
        );

        this.resetModeDropdown = addDropdownCard(
                Category.GENERAL,
                "Position Reset",
                "When scroll resets after moving off an item (or remembers per screen).",
                ctrlW,
                ResetMode.values(),
                () -> config.resetMode,
                v -> { config.resetMode = v; ScrollTextConfig.save(); ScrollableTextState.reset(); },
                null
        );

        this.updateCheckToggle = addToggleCard(
                Category.GENERAL,
                "Check for Updates",
                "Checks GitHub or Modrinth in the background for newer ScrollText releases.",
                config.checkUpdates,
                v -> { config.checkUpdates = v; ScrollTextConfig.save(); ScrollTextUpdateChecker.forceRecheck(); }
        );

        this.listeningKey = null;
        addKeyCard("Toggle Key", "Turns ScrollText on or off in the world. Esc clears.", ScrollTextClient.toggleKey, ctrlW);
        addKeyCard("Open Settings", "Opens this screen from the world. Esc clears.", ScrollTextClient.openKey, ctrlW);

        // Scrolling
        this.speedSlider = addSliderCard(
                Category.SCROLLING,
                "Scroll Speed",
                "Pixels scrolled per mouse wheel notch or arrow key press.",
                ctrlW, 5, 60, config.scrollStep, " px",
                v -> { config.scrollStep = v; ScrollTextConfig.save(); }
        );

        this.smoothToggle = addToggleCard(
                Category.SCROLLING,
                "Smooth Scrolling",
                "Smoothly animates scrolling between steps instead of snapping.",
                config.smoothScrolling,
                v -> { config.smoothScrolling = v; ScrollTextConfig.save(); }
        );

        this.invertToggle = addToggleCard(
                Category.SCROLLING,
                "Invert Scroll Direction",
                "Flips the mouse wheel scroll direction (natural scrolling).",
                config.invertScroll,
                v -> { config.invertScroll = v; ScrollTextConfig.save(); }
        );

        this.fastShiftToggle = addToggleCard(
                Category.SCROLLING,
                "Shift = Fast Scroll (3x)",
                "Hold Shift while scrolling to move 3x faster through long tooltips.",
                config.fastScrollShift,
                v -> { config.fastScrollShift = v; ScrollTextConfig.save(); }
        );

        this.keyboardToggle = addToggleCard(
                Category.SCROLLING,
                "Keyboard Scrolling",
                "Scroll active tooltips with Up/Down, Page Up/Down, Home, and End.",
                config.keyboardScrolling,
                v -> { config.keyboardScrolling = v; ScrollTextConfig.save(); }
        );

        // Layout
        this.stickyToggle = addToggleCard(
                Category.LAYOUT,
                "Sticky Item Name",
                "Keeps the item's title pinned at the top while scrolling below it.",
                config.stickyItemName,
                v -> { config.stickyItemName = v; ScrollTextConfig.save(); }
        );

        this.sideMarginToggle = addToggleCard(
                Category.LAYOUT,
                "Clamp Side Margins",
                "Applies Screen Margin to left/right edges so wide borders stay visible.",
                config.clampSideMargins,
                v -> { config.clampSideMargins = v; ScrollTextConfig.save(); }
        );

        this.marginSlider = addSliderCard(
                Category.LAYOUT,
                "Screen Margin",
                "Minimum pixel gap kept from the edges of your screen.",
                ctrlW, 4, 32, config.screenMargin, " px",
                v -> { config.screenMargin = v; ScrollTextConfig.save(); ScrollableTextState.reset(); }
        );

        // Theme & Style
        this.indicatorToggle = addToggleCard(
                Category.THEME_STYLE,
                "Scroll Indicator",
                "Shows scroll arrows and/or scrollbar on the right side of tooltips.",
                config.showScrollIndicator,
                v -> { config.showScrollIndicator = v; ScrollTextConfig.save(); }
        );

        this.indicatorStyleDropdown = addDropdownCard(
                Category.THEME_STYLE,
                "Indicator Style",
                "Choose between Arrows + Bar, Bar Only, or Arrows Only.",
                ctrlW,
                IndicatorStyle.values(),
                () -> config.indicatorStyle,
                v -> { config.indicatorStyle = v; ScrollTextConfig.save(); },
                null
        );

        this.colorSwatchWidget = new ColorSwatchWidget(0, 0, 18, 18);
        this.addWidget(this.colorSwatchWidget);

        this.indicatorColorDropdown = addDropdownCard(
                Category.THEME_STYLE,
                "Indicator Color",
                "Click the square or choose Custom to open the RGB color picker.",
                ctrlW - 22,
                IndicatorColor.values(),
                () -> config.indicatorColor,
                v -> {
                    config.indicatorColor = v;
                    ScrollTextConfig.save();
                    if (v == IndicatorColor.CUSTOM) {
                        openColorPicker();
                    }
                },
                c -> c == IndicatorColor.CUSTOM
                        ? (0xFF000000 | (config.customIndicatorColor & 0xFFFFFF))
                        : c.getPreviewColor()
        );

        this.edgeFadeToggle = addToggleCard(
                Category.THEME_STYLE,
                "Edge Fade",
                "Subtle dark fade on clipped edges when more text continues off-screen.",
                config.edgeFade,
                v -> { config.edgeFade = v; ScrollTextConfig.save(); }
        );

        this.scrollHintToggle = addToggleCard(
                Category.THEME_STYLE,
                "Scrollable Hint",
                "Shows a small Scroll footer bar at the bottom of scrollable tooltips.",
                config.scrollHint,
                v -> { config.scrollHint = v; ScrollTextConfig.save(); ScrollableTextState.reset(); }
        );

        rebuildFilteredCards();

        int footerBtnY = this.panelY + this.panelH - FOOTER_H + 7;
        int centerX = this.panelX + this.panelW / 2;

        this.resetButton = this.addWidget(Button.builder(Component.literal("Reset Defaults"), button -> {
            this.activeDropdown = null;
            this.colorPickerOpen = false;
            config.resetDefaults();
            ScrollableTextState.reset();
            this.enabledToggle.setEnabled(config.enabled);
            this.speedSlider.setIntValue(config.scrollStep);
            this.smoothToggle.setEnabled(config.smoothScrolling);
            this.invertToggle.setEnabled(config.invertScroll);
            this.fastShiftToggle.setEnabled(config.fastScrollShift);
            this.keyboardToggle.setEnabled(config.keyboardScrolling);
            this.stickyToggle.setEnabled(config.stickyItemName);
            this.sideMarginToggle.setEnabled(config.clampSideMargins);
            this.marginSlider.setIntValue(config.screenMargin);
            this.indicatorToggle.setEnabled(config.showScrollIndicator);
            this.edgeFadeToggle.setEnabled(config.edgeFade);
            this.scrollHintToggle.setEnabled(config.scrollHint);
            this.updateCheckToggle.setEnabled(config.checkUpdates);
            ScrollTextUpdateChecker.forceRecheck();
        }).bounds(centerX - 108, footerBtnY, 102, 20).build());

        this.doneButton = this.addWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(centerX + 6, footerBtnY, 102, 20)
                .build());
    }

    private static boolean matchesSearch(OptionCard card, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        return card.title().toLowerCase(Locale.ROOT).contains(q)
                || card.description().toLowerCase(Locale.ROOT).contains(q)
                || card.category().label.toLowerCase(Locale.ROOT).contains(q);
    }

    private void rebuildFilteredCards() {
        this.visibleCards.clear();
        for (OptionCard card : this.allCards) {
            boolean inCategory = (this.selectedCategory == Category.ALL || card.category() == this.selectedCategory);
            if (inCategory && matchesSearch(card, this.searchQuery)) {
                this.visibleCards.add(card);
            } else {
                card.control().visible = false;
                card.control().active = false;
                if (card.control() == this.indicatorColorDropdown) {
                    this.colorSwatchWidget.visible = false;
                    this.colorSwatchWidget.active = false;
                }
            }
        }
        int totalHeight = this.visibleCards.size() * CARD_HEIGHT + Math.max(0, this.visibleCards.size() - 1) * CARD_GAP;
        int visibleHeight = this.contentBottom - this.contentTop;
        this.maxScrollY = Math.max(0, totalHeight - visibleHeight);
        this.scrollY = Math.max(0, Math.min(this.scrollY, this.maxScrollY));
        updateCardPositions();
    }

    private int countMatchesInCategory(Category category) {
        int count = 0;
        for (OptionCard card : this.allCards) {
            if ((category == Category.ALL || card.category() == category) && matchesSearch(card, this.searchQuery)) {
                count++;
            }
        }
        return count;
    }

    private void openColorPicker() {
        ScrollTextConfig config = ScrollTextConfig.get();
        if (config.indicatorColor != IndicatorColor.CUSTOM) {
            config.customIndicatorColor = config.getIndicatorPreviewRgb() & 0xFFFFFF;
            config.indicatorColor = IndicatorColor.CUSTOM;
            ScrollTextConfig.save();
        }
        float[] hsv = rgbToHsv(config.customIndicatorColor);
        this.pickerHue = hsv[0];
        this.pickerSat = hsv[1];
        this.pickerVal = hsv[2];
        this.activeDropdown = null;
        this.setFocused(null);
        this.colorPickerOpen = true;
    }

    private void addKeyCard(String title, String desc, KeyMapping key, int ctrlW) {
        KeyBindWidget widget = new KeyBindWidget(0, 0, ctrlW, 18, key);
        this.addWidget(widget);
        this.allCards.add(new OptionCard(Category.CONTROLS, title, desc, widget));
    }

    private String keyConflicts(KeyMapping key) {
        if (key.isUnbound()) {
            return "";
        }
        List<String> names = new ArrayList<>();
        for (KeyMapping other : this.minecraft.options.keyMappings) {
            if (other != key && !other.isUnbound() && key.same(other)) {
                names.add(Component.translatable(other.getName()).getString());
            }
        }
        return String.join(", ", names);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.listeningKey != null) {
            this.listeningKey.setKey(event.isEscape() ? InputConstants.UNKNOWN : InputConstants.getKey(event));
            KeyMapping.resetMapping();
            this.minecraft.options.save();
            this.listeningKey = null;
            return true;
        }
        return super.keyPressed(event);
    }

    private ToggleSwitchWidget addToggleCard(Category category, String title, String desc, boolean initial, Consumer<Boolean> onChanged) {
        ToggleSwitchWidget toggle = new ToggleSwitchWidget(0, 0, 50, 16, initial, onChanged);
        this.addWidget(toggle);
        this.allCards.add(new OptionCard(category, title, desc, toggle));
        return toggle;
    }

    private IntSliderWidget addSliderCard(Category category, String title, String desc, int ctrlW, int min, int max, int initial, String suffix, IntConsumer onChanged) {
        IntSliderWidget slider = new IntSliderWidget(0, 0, ctrlW, 18, min, max, initial, suffix, onChanged);
        this.addWidget(slider);
        this.allCards.add(new OptionCard(category, title, desc, slider));
        return slider;
    }

    private <E extends Enum<E>> DropdownWidget<E> addDropdownCard(
            Category category,
            String title,
            String desc,
            int ctrlW,
            E[] values,
            Supplier<E> getter,
            Consumer<E> setter,
            Function<E, Integer> swatchProvider
    ) {
        DropdownWidget<E> dropdown = new DropdownWidget<>(0, 0, ctrlW, 18, values, getter, setter, swatchProvider);
        this.addWidget(dropdown);
        this.allCards.add(new OptionCard(category, title, desc, dropdown));
        return dropdown;
    }

    private int getCardWidth() {
        return Math.max(140, this.cardsAreaW - 14);
    }

    private int getControlWidth() {
        return Math.min(142, Math.max(84, getCardWidth() / 2 - 10));
    }

    private void updateCardPositions() {
        int cardX = this.cardsAreaX + 2;
        int ctrlW = getControlWidth();

        for (int i = 0; i < this.visibleCards.size(); i++) {
            OptionCard card = this.visibleCards.get(i);
            int cardY = this.contentTop + i * (CARD_HEIGHT + CARD_GAP) - this.scrollY;
            int ctrlX = cardX + 10;
            int ctrlY = cardY + 22 + (18 - card.control().getHeight()) / 2;

            boolean inView = (cardY + CARD_HEIGHT > this.contentTop) && (cardY < this.contentBottom);
            boolean active = inView && (ctrlY >= this.contentTop - 2) && (ctrlY + card.control().getHeight() <= this.contentBottom + 2);

            if (card.control() == this.indicatorColorDropdown) {
                this.colorSwatchWidget.setX(ctrlX);
                this.colorSwatchWidget.setY(ctrlY);
                this.colorSwatchWidget.visible = inView;
                this.colorSwatchWidget.active = active;

                this.indicatorColorDropdown.setX(ctrlX + 22);
                this.indicatorColorDropdown.setY(ctrlY);
                this.indicatorColorDropdown.setWidth(ctrlW - 22);
            } else {
                card.control().setX(ctrlX);
                card.control().setY(ctrlY);
                if (!(card.control() instanceof ToggleSwitchWidget)) {
                    card.control().setWidth(ctrlW);
                }
            }

            card.control().visible = inView;
            card.control().active = active;
        }
    }

    private int getDropdownX(DropdownWidget<?> dd) {
        return dd.getX();
    }

    private int getDropdownW(DropdownWidget<?> dd) {
        return dd.getWidth();
    }

    private int getDropdownH(DropdownWidget<?> dd) {
        return dd.values.length * DROPDOWN_ROW_H + 4;
    }

    private int getDropdownY(DropdownWidget<?> dd) {
        int belowY = dd.getY() + dd.getHeight() + 2;
        int dropH = getDropdownH(dd);
        if (belowY + dropH <= this.height - 6) {
            return belowY;
        }
        return Math.max(6, dd.getY() - dropH - 2);
    }

    private int getPickerX() {
        return (this.width - PICKER_W) / 2;
    }

    private int getPickerY() {
        return (this.height - PICKER_H) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        graphics.fill(this.panelX - 1, this.panelY - 1, this.panelX + this.panelW + 1, this.panelY + this.panelH + 1, 0xFF2B313C);
        graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, 0xEB12151C);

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

        String statusLabel = switch (ScrollTextUpdateChecker.getStatus()) {
            case UP_TO_DATE -> "Up to date";
            case OUTDATED -> "Outdated (v" + ScrollTextUpdateChecker.getLatestVersion() + ")";
            case CHECKING -> "Checking...";
            case NO_RELEASES -> "No releases yet";
            case ERROR -> "Offline";
            case DISABLED -> "";
        };
        if (!statusLabel.isEmpty()) {
            int statusColor = switch (ScrollTextUpdateChecker.getStatus()) {
                case UP_TO_DATE -> 0xFF66E870;
                case OUTDATED -> 0xFFFFAA33;
                default -> 0xFF8C96A6;
            };
            graphics.text(this.font, statusLabel, this.panelX + 10, this.panelY + 9, statusColor, false);
        }

        boolean overlayOpen = this.activeDropdown != null || this.colorPickerOpen;
        int effectiveMouseX = overlayOpen ? -1 : mouseX;
        int effectiveMouseY = overlayOpen ? -1 : mouseY;

        // Search bar row
        this.searchBox.extractRenderState(graphics, effectiveMouseX, effectiveMouseY, delta);
        this.clearSearchButton.extractRenderState(graphics, effectiveMouseX, effectiveMouseY, delta);

        // Left Categories Sidebar
        graphics.fill(this.sidebarX - 1, this.contentTop - 1, this.sidebarX + this.sidebarW + 1, this.contentBottom + 1, 0xFF282E3A);
        graphics.fill(this.sidebarX, this.contentTop, this.sidebarX + this.sidebarW, this.contentBottom, 0xFF151922);
        graphics.centeredText(this.font, Component.literal("Categories"), this.sidebarX + this.sidebarW / 2, this.contentTop + 6, 0xFF9AA4B5);
        graphics.fill(this.sidebarX + 6, this.contentTop + 18, this.sidebarX + this.sidebarW - 6, this.contentTop + 19, 0xFF232834);

        Category[] cats = Category.values();
        int catStartY = this.contentTop + 23;
        for (int i = 0; i < cats.length; i++) {
            int rowY = catStartY + i * (CAT_ROW_H + CAT_ROW_GAP);
            if (rowY + CAT_ROW_H > this.contentBottom) break;

            int matchCount = countMatchesInCategory(cats[i]);
            boolean hasMatches = matchCount > 0;
            boolean selected = cats[i] == this.selectedCategory;
            boolean hovered = hasMatches && !overlayOpen
                    && mouseX >= this.sidebarX + 3 && mouseX < this.sidebarX + this.sidebarW - 3
                    && mouseY >= rowY && mouseY < rowY + CAT_ROW_H;

            if (!hasMatches) {
                graphics.fill(this.sidebarX + 3, rowY, this.sidebarX + this.sidebarW - 3, rowY + CAT_ROW_H, 0xFF12151C);
            } else if (selected) {
                graphics.fill(this.sidebarX + 3, rowY, this.sidebarX + this.sidebarW - 3, rowY + CAT_ROW_H, 0xFF1D2C23);
                graphics.fill(this.sidebarX + 3, rowY + 2, this.sidebarX + 5, rowY + CAT_ROW_H - 2, 0xFF4CAF50);
            } else if (hovered) {
                graphics.fill(this.sidebarX + 3, rowY, this.sidebarX + this.sidebarW - 3, rowY + CAT_ROW_H, 0xFF222938);
            }

            int labelColor;
            int countColor;
            if (!hasMatches) {
                labelColor = 0xFF4A515E;
                countColor = 0xFF3A404B;
            } else if (selected) {
                labelColor = 0xFF7BE880;
                countColor = 0xFF56B860;
            } else if (hovered) {
                labelColor = 0xFFFFFFFF;
                countColor = 0xFF8C96A6;
            } else {
                labelColor = 0xFFB8C1D0;
                countColor = 0xFF6B7485;
            }

            graphics.text(this.font, cats[i].label, this.sidebarX + 10, rowY + 7, labelColor, false);

            String countStr = String.valueOf(matchCount);
            int countW = this.font.width(countStr);
            graphics.text(this.font, countStr, this.sidebarX + this.sidebarW - countW - 8, rowY + 7, countColor, false);
        }

        // Vertical divider between sidebar and cards
        graphics.fill(this.cardsAreaX - 4, this.contentTop, this.cardsAreaX - 3, this.contentBottom, 0xFF232834);

        // Right Cards Area
        int cardX = this.cardsAreaX + 2;
        int cardW = getCardWidth();
        int ctrlW = getControlWidth();

        graphics.enableScissor(this.cardsAreaX, this.contentTop, this.panelX + this.panelW - 6, this.contentBottom);
        if (this.visibleCards.isEmpty()) {
            String msg = "No settings match \"" + this.searchQuery.trim() + "\"";
            graphics.centeredText(
                    this.font,
                    Component.literal(msg),
                    this.cardsAreaX + this.cardsAreaW / 2,
                    this.contentTop + (this.contentBottom - this.contentTop) / 2 - 4,
                    0xFF7F8898
            );
        } else {
            for (int i = 0; i < this.visibleCards.size(); i++) {
                OptionCard card = this.visibleCards.get(i);
                int cardY = this.contentTop + i * (CARD_HEIGHT + CARD_GAP) - this.scrollY;
                if (cardY + CARD_HEIGHT < this.contentTop || cardY > this.contentBottom) {
                    continue;
                }

                graphics.fill(cardX - 1, cardY - 1, cardX + cardW + 1, cardY + CARD_HEIGHT + 1, 0xFF282E3A);
                graphics.fill(cardX, cardY, cardX + cardW, cardY + CARD_HEIGHT, 0xFF181C24);
                graphics.fill(cardX + 6, cardY + 17, cardX + cardW - 6, cardY + 18, 0xFF232834);

                graphics.text(this.font, card.title(), cardX + 10, cardY + 5, 0xFFEAEFF7, false);

                if (card.control() == this.indicatorColorDropdown) {
                    this.colorSwatchWidget.extractRenderState(graphics, effectiveMouseX, effectiveMouseY, delta);
                }
                card.control().extractRenderState(graphics, effectiveMouseX, effectiveMouseY, delta);

                int descX = cardX + 10 + ctrlW + 12;
                int descW = Math.max(40, (cardX + cardW - 8) - descX);
                String description = card.description();
                int descColor = 0xFF99A3B4;
                if (card.control() instanceof KeyBindWidget bind) {
                    String conflicts = keyConflicts(bind.key);
                    if (!conflicts.isEmpty()) {
                        description = "Key also used by: " + conflicts;
                        descColor = 0xFFFFAA33;
                    }
                }
                List<FormattedCharSequence> lines = this.font.split(Component.literal(description), descW);
                int lineY = cardY + 21;
                for (int l = 0; l < Math.min(2, lines.size()); l++) {
                    graphics.text(this.font, lines.get(l), descX, lineY + l * 10, descColor, false);
                }
            }
        }
        graphics.disableScissor();

        if (this.maxScrollY > 0) {
            int trackX = this.panelX + this.panelW - 11;
            int trackTop = this.contentTop + 2;
            int trackBottom = this.contentBottom - 2;
            int trackH = trackBottom - trackTop;
            int totalH = this.visibleCards.size() * CARD_HEIGHT + Math.max(0, this.visibleCards.size() - 1) * CARD_GAP;

            graphics.fill(trackX, trackTop, trackX + 3, trackBottom, 0x33FFFFFF);
            int thumbH = Math.max(16, Math.round((float) (this.contentBottom - this.contentTop) / totalH * trackH));
            thumbH = Math.min(trackH, thumbH);
            int thumbY = trackTop + Math.round((float) this.scrollY / this.maxScrollY * (trackH - thumbH));
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xCC9AA6BA);
        }

        int footerY = this.panelY + this.panelH - FOOTER_H;
        graphics.fill(this.panelX, footerY, this.panelX + this.panelW, footerY + 1, 0xFF2B313C);
        graphics.fill(this.panelX, footerY + 1, this.panelX + this.panelW, this.panelY + this.panelH, 0xFF161A22);

        this.resetButton.extractRenderState(graphics, effectiveMouseX, effectiveMouseY, delta);
        this.doneButton.extractRenderState(graphics, effectiveMouseX, effectiveMouseY, delta);

        if (this.activeDropdown != null && this.activeDropdown.visible) {
            graphics.nextStratum();
            renderActiveDropdown(graphics, this.activeDropdown, mouseX, mouseY);
        }

        if (this.colorPickerOpen) {
            graphics.nextStratum();
            renderColorPickerPopup(graphics, mouseX, mouseY);
        }
    }

    private <E extends Enum<E>> void renderActiveDropdown(GuiGraphicsExtractor graphics, DropdownWidget<E> dd, int mouseX, int mouseY) {
        int dx = getDropdownX(dd);
        int dy = getDropdownY(dd);
        int dw = getDropdownW(dd);
        int dh = getDropdownH(dd);

        graphics.fill(dx - 1, dy - 1, dx + dw + 1, dy + dh + 1, 0xFF4CAF50);
        graphics.fill(dx, dy, dx + dw, dy + dh, 0xF7151922);

        E current = dd.getter.get();
        E[] values = dd.values;
        for (int i = 0; i < values.length; i++) {
            int rowY = dy + 2 + i * DROPDOWN_ROW_H;
            boolean hovered = mouseX >= dx && mouseX < dx + dw && mouseY >= rowY && mouseY < rowY + DROPDOWN_ROW_H;
            boolean selected = values[i] == current;

            if (hovered) {
                graphics.fill(dx + 2, rowY, dx + dw - 2, rowY + DROPDOWN_ROW_H, 0xFF293245);
            } else if (selected) {
                graphics.fill(dx + 2, rowY, dx + dw - 2, rowY + DROPDOWN_ROW_H, 0xFF1D2922);
            }

            int textX = dx + 6;
            if (dd.swatchProvider != null) {
                int swatchColor = dd.swatchProvider.apply(values[i]);
                int sx = dx + 6;
                int sy = rowY + 4;
                graphics.fill(sx, sy, sx + 10, sy + 10, 0xFF485264);
                graphics.fill(sx + 1, sy + 1, sx + 9, sy + 9, swatchColor);
                textX = sx + 14;
            }

            String label = values[i].toString();
            int textColor = selected ? 0xFF66E06B : (hovered ? 0xFFFFFFFF : 0xFFD0D6E0);
            graphics.text(this.font, label, textX, rowY + 5, textColor, false);

            if (selected) {
                int checkW = this.font.width("✓");
                graphics.text(this.font, "✓", dx + dw - checkW - 6, rowY + 5, 0xFF66E06B, false);
            }
        }
    }

    private void renderColorPickerPopup(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, 0x88000000);

        int px = getPickerX();
        int py = getPickerY();

        graphics.fill(px - 1, py - 1, px + PICKER_W + 1, py + PICKER_H + 1, 0xFF4CAF50);
        graphics.fill(px, py, px + PICKER_W, py + PICKER_H, 0xFA141821);
        graphics.text(this.font, "Custom Indicator Color", px + 10, py + 7, 0xFFFFFFFF, false);

        int sqX = px + 10;
        int sqY = py + 24;
        graphics.fill(sqX - 1, sqY - 1, sqX + SQ_W + 1, sqY + SQ_H + 1, 0xFF444E60);
        for (int gy = 0; gy < SQ_H; gy += 4) {
            float v = 1.0f - (gy + 2.0f) / SQ_H;
            for (int gx = 0; gx < SQ_W; gx += 4) {
                float s = (gx + 2.0f) / SQ_W;
                int rgb = hsvToRgb(this.pickerHue, s, v);
                graphics.fill(sqX + gx, sqY + gy, sqX + gx + 4, sqY + gy + 4, 0xFF000000 | rgb);
            }
        }

        int cx = sqX + Math.round(this.pickerSat * (SQ_W - 1));
        int cy = sqY + Math.round((1.0f - this.pickerVal) * (SQ_H - 1));
        graphics.fill(cx - 3, cy - 3, cx + 4, cy + 4, 0xFF000000);
        graphics.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFFFFFFFF);
        graphics.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFF000000 | (ScrollTextConfig.get().customIndicatorColor & 0xFFFFFF));

        int hueX = sqX + SQ_W + 8;
        int hueY = sqY;
        graphics.fill(hueX - 1, hueY - 1, hueX + HUE_W + 1, hueY + HUE_H + 1, 0xFF444E60);
        for (int gy = 0; gy < HUE_H; gy += 3) {
            float h = (gy + 1.5f) / HUE_H;
            int rgb = hsvToRgb(h, 1.0f, 1.0f);
            graphics.fill(hueX, hueY + gy, hueX + HUE_W, hueY + gy + 3, 0xFF000000 | rgb);
        }

        int hy = hueY + Math.round(this.pickerHue * (HUE_H - 1));
        graphics.fill(hueX - 2, hy - 1, hueX + HUE_W + 2, hy + 2, 0xFFFFFFFF);
        graphics.fill(hueX - 1, hy, hueX + HUE_W + 1, hy + 1, 0xFF000000);

        int infoX = hueX + HUE_W + 10;
        int currentRgb = ScrollTextConfig.get().customIndicatorColor & 0xFFFFFF;
        int r = (currentRgb >> 16) & 0xFF;
        int g = (currentRgb >> 8) & 0xFF;
        int b = currentRgb & 0xFF;

        graphics.fill(infoX, sqY, infoX + 54, sqY + 34, 0xFF5A657A);
        graphics.fill(infoX + 1, sqY + 1, infoX + 53, sqY + 33, 0xFF10131A);
        graphics.fill(infoX + 2, sqY + 2, infoX + 52, sqY + 32, 0xFF000000 | currentRgb);

        graphics.text(this.font, String.format("#%06X", currentRgb), infoX, sqY + 42, 0xFFFFFFFF, false);
        graphics.text(this.font, "R: " + r, infoX, sqY + 56, 0xFFFF8888, false);
        graphics.text(this.font, "G: " + g, infoX, sqY + 68, 0xFF88FF88, false);
        graphics.text(this.font, "B: " + b, infoX, sqY + 80, 0xFF88BBFF, false);

        int doneX = px + PICKER_W - 66;
        int doneY = py + PICKER_H - 25;
        int doneW = 56;
        int doneH = 18;
        boolean doneHovered = mouseX >= doneX && mouseX < doneX + doneW && mouseY >= doneY && mouseY < doneY + doneH;
        graphics.fill(doneX - 1, doneY - 1, doneX + doneW + 1, doneY + doneH + 1, doneHovered ? 0xFF66E870 : 0xFF3E4758);
        graphics.fill(doneX, doneY, doneX + doneW, doneY + doneH, doneHovered ? 0xFF283446 : 0xFF1F2532);
        graphics.centeredText(this.font, Component.literal("Done"), doneX + doneW / 2, doneY + 5, 0xFFFFFFFF);
    }

    private void updatePickerFromSquare(double mouseX, double mouseY) {
        int sqX = getPickerX() + 10;
        int sqY = getPickerY() + 24;
        this.pickerSat = Math.max(0.0f, Math.min(1.0f, (float) (mouseX - sqX) / (SQ_W - 1)));
        this.pickerVal = Math.max(0.0f, Math.min(1.0f, 1.0f - (float) (mouseY - sqY) / (SQ_H - 1)));
        applyPickerColor();
    }

    private void updatePickerFromHue(double mouseY) {
        int hueY = getPickerY() + 24;
        this.pickerHue = Math.max(0.0f, Math.min(0.9999f, (float) (mouseY - hueY) / (HUE_H - 1)));
        applyPickerColor();
    }

    private void applyPickerColor() {
        ScrollTextConfig config = ScrollTextConfig.get();
        config.indicatorColor = IndicatorColor.CUSTOM;
        config.customIndicatorColor = hsvToRgb(this.pickerHue, this.pickerSat, this.pickerVal);
        ScrollTextConfig.save();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        this.listeningKey = null;
        if (this.colorPickerOpen) {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                int px = getPickerX();
                int py = getPickerY();
                int sqX = px + 10;
                int sqY = py + 24;
                int hueX = sqX + SQ_W + 8;
                int hueY = sqY;
                int doneX = px + PICKER_W - 66;
                int doneY = py + PICKER_H - 25;

                if (event.x() >= sqX && event.x() < sqX + SQ_W && event.y() >= sqY && event.y() < sqY + SQ_H) {
                    this.draggingPickerSquare = true;
                    updatePickerFromSquare(event.x(), event.y());
                    return true;
                }
                if (event.x() >= hueX && event.x() < hueX + HUE_W && event.y() >= hueY && event.y() < hueY + HUE_H) {
                    this.draggingHueBar = true;
                    updatePickerFromHue(event.y());
                    return true;
                }
                if (event.x() >= doneX && event.x() < doneX + 56 && event.y() >= doneY && event.y() < doneY + 18) {
                    this.colorPickerOpen = false;
                    this.colorSwatchWidget.playDownSound(this.minecraft.getSoundManager());
                    return true;
                }
                if (event.x() < px || event.x() >= px + PICKER_W || event.y() < py || event.y() >= py + PICKER_H) {
                    this.colorPickerOpen = false;
                }
                return true;
            }
            this.colorPickerOpen = false;
            return true;
        }

        if (this.activeDropdown != null) {
            DropdownWidget<?> dd = this.activeDropdown;
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                int dx = getDropdownX(dd);
                int dy = getDropdownY(dd);
                int dw = getDropdownW(dd);
                int dh = getDropdownH(dd);

                if (event.x() >= dx && event.x() < dx + dw && event.y() >= dy && event.y() < dy + dh) {
                    int idx = (int) ((event.y() - (dy + 2)) / DROPDOWN_ROW_H);
                    this.activeDropdown = null;
                    dd.selectIndex(idx);
                    dd.playDownSound(this.minecraft.getSoundManager());
                    return true;
                }

                this.activeDropdown = null;
                if (dd.isMouseOver(event.x(), event.y())) {
                    dd.playDownSound(this.minecraft.getSoundManager());
                    return true;
                }
            } else {
                this.activeDropdown = null;
            }
        }

        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && event.x() >= this.sidebarX + 3 && event.x() < this.sidebarX + this.sidebarW - 3
                && event.y() >= this.contentTop && event.y() < this.contentBottom) {
            Category[] cats = Category.values();
            int catStartY = this.contentTop + 23;
            for (int i = 0; i < cats.length; i++) {
                int rowY = catStartY + i * (CAT_ROW_H + CAT_ROW_GAP);
                if (rowY + CAT_ROW_H > this.contentBottom) break;
                if (event.y() >= rowY && event.y() < rowY + CAT_ROW_H) {
                    this.setFocused(null);
                    if (countMatchesInCategory(cats[i]) > 0) {
                        if (this.selectedCategory != cats[i]) {
                            this.selectedCategory = cats[i];
                            this.scrollY = 0;
                            rebuildFilteredCards();
                        }
                        this.resetButton.playDownSound(this.minecraft.getSoundManager());
                    }
                    return true;
                }
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.colorPickerOpen) {
            if (this.draggingPickerSquare) {
                updatePickerFromSquare(event.x(), event.y());
                return true;
            }
            if (this.draggingHueBar) {
                updatePickerFromHue(event.y());
                return true;
            }
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.draggingPickerSquare = false;
        this.draggingHueBar = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.colorPickerOpen) {
            return true;
        }
        if (this.maxScrollY > 0
                && mouseX >= this.cardsAreaX && mouseX <= this.panelX + this.panelW
                && mouseY >= this.contentTop && mouseY <= this.contentBottom) {
            this.activeDropdown = null;
            this.scrollY = Math.max(0, Math.min(this.maxScrollY, this.scrollY - (int) Math.round(verticalAmount * 22)));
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

    private static int hsvToRgb(float h, float s, float v) {
        h = ((h % 1.0f) + 1.0f) % 1.0f;
        float c = v * s;
        float x = c * (1.0f - Math.abs((h * 6.0f) % 2.0f - 1.0f));
        float m = v - c;
        float r1, g1, b1;
        int sector = (int) (h * 6.0f);
        switch (sector) {
            case 0 -> { r1 = c; g1 = x; b1 = 0; }
            case 1 -> { r1 = x; g1 = c; b1 = 0; }
            case 2 -> { r1 = 0; g1 = c; b1 = x; }
            case 3 -> { r1 = 0; g1 = x; b1 = c; }
            case 4 -> { r1 = x; g1 = 0; b1 = c; }
            default -> { r1 = c; g1 = 0; b1 = x; }
        }
        int r = Math.max(0, Math.min(255, Math.round((r1 + m) * 255.0f)));
        int g = Math.max(0, Math.min(255, Math.round((g1 + m) * 255.0f)));
        int b = Math.max(0, Math.min(255, Math.round((b1 + m) * 255.0f)));
        return (r << 16) | (g << 8) | b;
    }

    private static float[] rgbToHsv(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;

        float h = 0.0f;
        if (delta > 1e-5f) {
            if (max == r) {
                h = ((g - b) / delta) % 6.0f;
            } else if (max == g) {
                h = (b - r) / delta + 2.0f;
            } else {
                h = (r - g) / delta + 4.0f;
            }
            h /= 6.0f;
            if (h < 0.0f) h += 1.0f;
        }
        float s = max > 1e-5f ? (delta / max) : 0.0f;
        return new float[]{h, s, max};
    }

    private final class KeyBindWidget extends AbstractWidget {
        private final KeyMapping key;

        KeyBindWidget(int x, int y, int width, int height, KeyMapping key) {
            super(x, y, width, height, Component.empty());
            this.key = key;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();
            boolean listening = ScrollTextScreen.this.listeningKey == this.key;
            String label = listening ? "> press a key <"
                    : key.isUnbound() ? "Not bound" : key.getTranslatedKeyMessage().getString();

            graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, listening ? 0xFF4CAF50 : 0xFF394150);
            graphics.fill(x, y, x + w, y + h, this.isHovered() ? 0xFF262D3B : 0xFF1F2430);
            graphics.centeredText(ScrollTextScreen.this.font, Component.literal(label), x + (w - h) / 2, y + (h - 8) / 2, 0xFFFFFFFF);
            int clearX = x + w - h;
            boolean overX = mouseX >= clearX && mouseX < x + w && mouseY >= y && mouseY < y + h;
            graphics.fill(clearX, y, x + w, y + h, overX ? 0xFFE04B4B : 0xFFB03030);
            graphics.centeredText(ScrollTextScreen.this.font, Component.literal("X"), clearX + h / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            ScrollTextScreen.this.setFocused(null);
            if (event.x() >= this.getX() + this.getWidth() - this.getHeight()) {
                this.key.setKey(InputConstants.UNKNOWN);
                KeyMapping.resetMapping();
                ScrollTextScreen.this.minecraft.options.save();
                return;
            }
            ScrollTextScreen.this.listeningKey = this.key;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    private final class ClearSearchButton extends AbstractWidget {
        ClearSearchButton(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty());
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean hasText = !ScrollTextScreen.this.searchQuery.isEmpty();
            this.active = hasText;

            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();

            int border = hasText && this.isHovered() ? 0xFF5A657A : 0xFF323947;
            int bg = hasText && this.isHovered() ? 0xFF283040 : 0xFF1A1E28;
            int textColor = hasText ? (this.isHovered() ? 0xFFFFFFFF : 0xFFC0C8D6) : 0xFF4A515E;

            graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, border);
            graphics.fill(x, y, x + w, y + h, bg);
            graphics.centeredText(ScrollTextScreen.this.font, Component.literal("✕"), x + w / 2, y + 5, textColor);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            if (!ScrollTextScreen.this.searchQuery.isEmpty()) {
                ScrollTextScreen.this.searchBox.setValue("");
                ScrollTextScreen.this.setFocused(ScrollTextScreen.this.searchBox);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    private final class ColorSwatchWidget extends AbstractWidget {
        ColorSwatchWidget(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty());
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();
            int color = ScrollTextConfig.get().getIndicatorPreviewRgb();

            int border = this.isHovered() ? 0xFF7BE880 : 0xFF5A657A;
            graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, border);
            graphics.fill(x, y, x + w, y + h, 0xFF10131A);
            graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, color);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            ScrollTextScreen.this.openColorPicker();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    private final class DropdownWidget<E extends Enum<E>> extends AbstractWidget {
        final E[] values;
        final Supplier<E> getter;
        final Consumer<E> setter;
        final Function<E, Integer> swatchProvider;

        DropdownWidget(int x, int y, int width, int height, E[] values, Supplier<E> getter, Consumer<E> setter, Function<E, Integer> swatchProvider) {
            super(x, y, width, height, Component.empty());
            this.values = values;
            this.getter = getter;
            this.setter = setter;
            this.swatchProvider = swatchProvider;
        }

        void selectIndex(int idx) {
            if (idx >= 0 && idx < this.values.length) {
                this.setter.accept(this.values[idx]);
            }
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();
            boolean isOpen = ScrollTextScreen.this.activeDropdown == this;

            int border = isOpen ? 0xFF4CAF50 : (this.isHovered() ? 0xFF5A657A : 0xFF394150);
            int bg = this.isHovered() ? 0xFF262D3B : 0xFF1F2430;

            graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, border);
            graphics.fill(x, y, x + w, y + h, bg);

            String valueText = this.getter.get().toString();
            String arrow = isOpen ? "▲" : "▼";
            int arrowW = ScrollTextScreen.this.font.width(arrow);

            graphics.enableScissor(x + 4, y, x + w - arrowW - 8, y + h);
            graphics.text(ScrollTextScreen.this.font, valueText, x + 6, y + (h - 8) / 2, 0xFFFFFFFF, false);
            graphics.disableScissor();

            graphics.text(ScrollTextScreen.this.font, arrow, x + w - arrowW - 6, y + (h - 8) / 2, 0xFF9AA4B5, false);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            ScrollTextScreen.this.setFocused(null);
            ScrollTextScreen.this.activeDropdown = (ScrollTextScreen.this.activeDropdown == this) ? null : this;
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
            ScrollTextScreen.this.setFocused(null);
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
        private final Consumer<Boolean> onChanged;
        private boolean enabled;

        ToggleSwitchWidget(int x, int y, int width, int height, boolean initial, Consumer<Boolean> onChanged) {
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
            ScrollTextScreen.this.setFocused(null);
            this.enabled = !this.enabled;
            this.onChanged.accept(this.enabled);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }
}