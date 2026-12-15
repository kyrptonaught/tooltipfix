package net.kyrptonaught.tooltipfix.test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.kyrptonaught.tooltipfix.Helper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;

public class TooltipFixClientTest implements FabricClientGameTest {
	private static final String LONG_TEXT = "This tooltip line is far too long to fit on the screen next to the mouse, so Tooltip Fix has to wrap it onto several lines";
	private int failures = 0;

	@Override
	public void runTest(ClientGameTestContext context) {
		checkHelper(context);
		checkRenderedTooltip(context);
		checkItemTooltip(context);

		log(failures == 0 ? "all checks passed" : failures + " checks failed");
		if (failures > 0) {
			throw new AssertionError(failures + " Tooltip Fix checks failed");
		}
	}

	/** Calls the wrapping logic directly on a long line and on a line with a literal \n. */
	private void checkHelper(ClientGameTestContext context) {
		int[] result = context.computeOnClient(mc -> {
			Font font = mc.font;
			int screenWidth = 427;
			List<ClientTooltipComponent> lines = new ArrayList<>();
			lines.add(ClientTooltipComponent.create(Component.literal(LONG_TEXT).getVisualOrderText()));
			int x = 380;
			Helper.newFix(lines, font, x, screenWidth);
			int widest = lines.stream().mapToInt(l -> l.getWidth(font)).max().orElse(0);
			int renderX = Helper.shouldFlip(lines, font, x);

			List<ClientTooltipComponent> split = new ArrayList<>();
			split.add(ClientTooltipComponent.create(Component.literal("first\\nsecond").getVisualOrderText()));
			Helper.newFix(split, font, 10, screenWidth);
			return new int[] {lines.size(), widest, renderX, split.size(), font.width(LONG_TEXT)};
		});
		log("long line " + result[4] + "px became " + result[0] + " lines, widest " + result[1] + "px, drawn at x=" + result[2]);
		check(result[0] > 1, "a line wider than the screen is wrapped (" + result[0] + " lines)");
		check(result[1] <= 380 - 28, "wrapped lines fit to the left of the mouse (" + result[1] + "px)");
		check(result[2] >= 0 && result[2] + result[1] <= 380, "the tooltip flips to the left of the mouse (x=" + result[2] + ")");
		check(result[3] == 2, "a literal \\n splits the line in two (" + result[3] + " lines)");
	}

	/** Draws a long tooltip near the right edge over black and checks that nothing reaches the screen edge. */
	private void checkRenderedTooltip(ClientGameTestContext context) {
		context.setScreen(TooltipScreen::new);
		context.waitForScreen(TooltipScreen.class);
		context.waitTicks(5);
		Path shot = context.takeScreenshot("tooltipfix-long-tooltip");
		BufferedImage image = read(shot);
		int w = image.getWidth(), h = image.getHeight();
		int edgeNonBlack = 0, tooltipPixels = 0;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				boolean black = (image.getRGB(x, y) & 0xFFFFFF) == 0;
				if (!black) {
					tooltipPixels++;
					if (x >= w - 4) edgeNonBlack++;
				}
			}
		}
		check(tooltipPixels > 5000, "the tooltip is drawn (" + tooltipPixels + " pixels)");
		check(edgeNonBlack == 0, "the tooltip stays off the right screen edge (" + edgeNonBlack + " edge pixels)");
		context.setScreen(() -> null);
	}

	/** Hovers an item with a long name in the player inventory, for a visual check. */
	private void checkItemTooltip(ClientGameTestContext context) {
		try (TestSingleplayerContext sp = context.worldBuilder().create()) {
			sp.getServer().runCommand("give @a minecraft:diamond_sword[minecraft:custom_name='" + LONG_TEXT.replace("'", "") + "'] 1");
			context.waitFor(mc -> mc.player != null && !mc.player.getInventory().getItem(0).isEmpty(), 100);
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitForScreen(InventoryScreen.class);
			context.waitTicks(5);
			int[] slot = context.computeOnClient(mc -> {
				InventoryScreen screen = (InventoryScreen) mc.gui.screen();
				Slot s = screen.getMenu().slots.stream().filter(x -> x.getContainerSlot() == 0 && x.container == mc.player.getInventory()).findFirst().orElseThrow();
				int left = (screen.width - 176) / 2;
				int top = (screen.height - 166) / 2;
				return new int[] {left + s.x + 8, top + s.y + 8};
			});
			double scale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
			context.getInput().setCursorPos(slot[0] * scale, slot[1] * scale);
			context.waitTicks(5);
			BufferedImage image = read(context.takeScreenshot("tooltipfix-item-tooltip"));
			check(image.getWidth() > 0, "the item tooltip screenshot was taken");
			context.setScreen(() -> null);
		}
	}

	public static class TooltipScreen extends Screen {
		public TooltipScreen() {
			super(Component.literal("Tooltip Fix test"));
		}

		@Override
		public void extractRenderState(GuiGraphicsExtractor graphics) {
			graphics.fill(0, 0, this.width, this.height, 0xFF000000);
			graphics.setTooltipForNextFrame(this.font, Component.literal(LONG_TEXT), this.width - 50, 40);
		}

		@Override
		public void extractBackground(GuiGraphicsExtractor graphics) {
		}
	}

	private static BufferedImage read(Path path) {
		try {
			return ImageIO.read(path.toFile());
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private void check(boolean ok, String what) {
		if (!ok) {
			failures++;
		}
		log((ok ? "ok: " : "FAIL: ") + what);
	}

	private static void log(String message) {
		System.out.println("[TooltipFixTest] " + message);
	}
}
