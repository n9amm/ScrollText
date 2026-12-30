package io.github.n9amm.scrolltext.client.compat;

import io.github.n9amm.scrolltext.client.ScrollTextLinks;
import io.github.n9amm.scrolltext.client.ScrollTextUpdateChecker;
import io.github.n9amm.scrolltext.client.ScrollTextUpdateChecker.Status;
import com.mojang.blaze3d.platform.InputConstants;
import java.net.URI;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class ScrollTextMenuScreen extends Screen {
    private static final Identifier ICON_TEXTURE = Identifier.fromNamespaceAndPath("scrolltext", "icon.png");
    private static final URI SOURCE_URI = URI.create("https://github.com/n9amm/ScrollText");

    private final Screen parent;
    private Button modrinthButton;
    private Button curseforgeButton;
    private String statusMessage = "";
    private int startY;

    private int badgeX;
    private int badgeY;
    private int badgeW;
    private int badgeH;
    private boolean badgeClickable;

    public ScrollTextMenuScreen(Screen parent) {
        super(Component.literal("ScrollText"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        this.startY = Math.max(46, this.height / 2 - 48);
        int fullWidth = 220;
        int halfWidth = 107;
        int gap = 6;
        int leftX = centerX - fullWidth / 2;
        int rightX = leftX + halfWidth + gap;

        this.statusMessage = "";
        ScrollTextUpdateChecker.checkOnStartup();

        this.addRenderableWidget(Button.builder(Component.literal("Open Config..."), button -> {
            if (this.minecraft != null && this.minecraft.gui != null) {
                this.minecraft.gui.setScreen(new ScrollTextScreen(this));
            }
        }).bounds(leftX, this.startY, fullWidth, 20).build());

        this.modrinthButton = Button.builder(Component.literal("Modrinth"), button -> {
            URI uri = ScrollTextLinks.parseValidUri(ScrollTextLinks.getModrinthUrl());
            if (uri != null) {
                this.statusMessage = "";
                ConfirmLinkScreen.confirmLinkNow(this, uri);
            } else {
                button.setMessage(Component.literal("empty for now..."));
                this.curseforgeButton.setMessage(Component.literal("CurseForge"));
                this.statusMessage = "Modrinth link: empty for now...";
            }
        }).bounds(leftX, this.startY + 26, halfWidth, 20).build();
        this.addRenderableWidget(this.modrinthButton);

        this.curseforgeButton = Button.builder(Component.literal("CurseForge"), button -> {
            URI uri = ScrollTextLinks.parseValidUri(ScrollTextLinks.getCurseforgeUrl());
            if (uri != null) {
                this.statusMessage = "";
                ConfirmLinkScreen.confirmLinkNow(this, uri);
            } else {
                button.setMessage(Component.literal("empty for now..."));
                this.modrinthButton.setMessage(Component.literal("Modrinth"));
                this.statusMessage = "CurseForge link: empty for now...";
            }
        }).bounds(rightX, this.startY + 26, halfWidth, 20).build();
        this.addRenderableWidget(this.curseforgeButton);

        this.addRenderableWidget(Button.builder(Component.literal("Source"), button -> {
            this.statusMessage = "";
            ConfirmLinkScreen.confirmLinkNow(this, SOURCE_URI);
        }).bounds(leftX, this.startY + 52, halfWidth, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Credits"), button -> {
            if (this.minecraft != null && this.minecraft.gui != null) {
                this.minecraft.gui.setScreen(new ScrollTextCreditsScreen(this));
            }
        }).bounds(rightX, this.startY + 52, halfWidth, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("What's New"), button -> {
            if (this.minecraft != null && this.minecraft.gui != null) {
                this.minecraft.gui.setScreen(new ScrollTextWhatsNewScreen(this));
            }
        }).bounds(leftX, this.startY + 78, fullWidth, 20).build());

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(leftX, this.startY + 104, fullWidth, 20)
                .build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        String version = FabricLoader.getInstance()
                .getModContainer("scrolltext")
                .map(c -> "v" + c.getMetadata().getVersion().getFriendlyString())
                .orElse("");
        String headerText = version.isEmpty() ? "ScrollText" : "ScrollText " + version;

        Status updateStatus = ScrollTextUpdateChecker.getStatus();
        String badgeText = switch (updateStatus) {
            case CHECKING -> "(Checking...)";
            case UP_TO_DATE -> "(Up to date)";
            case OUTDATED -> "(Outdated! v" + ScrollTextUpdateChecker.getLatestVersion() + ")";
            case NO_RELEASES -> "(No releases yet)";
            case ERROR -> "(Update check failed)";
            case DISABLED -> "";
        };

        int badgeColor = switch (updateStatus) {
            case UP_TO_DATE -> 0xFF66E870;
            case OUTDATED -> 0xFFFFAA33;
            case CHECKING, NO_RELEASES, ERROR, DISABLED -> 0xFF9AA4B5;
        };

        int iconSize = 18;
        int gap = 6;
        int badgeGap = badgeText.isEmpty() ? 0 : 6;
        int headerTextW = this.font.width(headerText);
        int badgeTextW = badgeText.isEmpty() ? 0 : this.font.width(badgeText);
        int totalHeaderWidth = iconSize + gap + headerTextW + badgeGap + badgeTextW;

        int headerX = (this.width - totalHeaderWidth) / 2;
        int headerY = this.startY - 28;

        graphics.blit(RenderPipelines.GUI_TEXTURED, ICON_TEXTURE, headerX, headerY, 0.0f, 0.0f, iconSize, iconSize, iconSize, iconSize);
        graphics.text(this.font, headerText, headerX + iconSize + gap, headerY + 5, 0xFFFFFFFF, true);

        this.badgeClickable = false;
        if (!badgeText.isEmpty()) {
            this.badgeX = headerX + iconSize + gap + headerTextW + badgeGap;
            this.badgeY = headerY + 5;
            this.badgeW = badgeTextW;
            this.badgeH = 10;
            this.badgeClickable = (updateStatus == Status.OUTDATED);

            boolean hovered = this.badgeClickable
                    && mouseX >= this.badgeX && mouseX <= this.badgeX + this.badgeW
                    && mouseY >= this.badgeY - 1 && mouseY <= this.badgeY + this.badgeH;

            graphics.text(this.font, badgeText, this.badgeX, this.badgeY, hovered ? 0xFFFFCC66 : badgeColor, true);
            if (hovered) {
                graphics.fill(this.badgeX, this.badgeY + 9, this.badgeX + this.badgeW, this.badgeY + 10, 0xFFFFCC66);
            }
        }

        if (!this.statusMessage.isEmpty()) {
            graphics.centeredText(this.font, Component.literal(this.statusMessage), this.width / 2, this.startY + 132, 0xFFFFCC66);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.badgeClickable
                && event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && event.x() >= this.badgeX && event.x() <= this.badgeX + this.badgeW
                && event.y() >= this.badgeY - 1 && event.y() <= this.badgeY + this.badgeH) {
            URI uri = ScrollTextLinks.parseValidUri(ScrollTextUpdateChecker.getReleaseUrl());
            if (uri != null) {
                ConfirmLinkScreen.confirmLinkNow(this, uri);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null && this.minecraft.gui != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }
}