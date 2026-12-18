package com.nevin.twizkit.feature;

import com.mojang.blaze3d.platform.NativeImage;
import com.nevin.twizkit.Keybinds;
import com.nevin.twizkit.TwizKit;
import com.nevin.twizkit.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Screenshots, Essential-style: after F2 a preview card appears (and the picture can be copied
 * to the clipboard straight away); the gallery and viewer screens show, copy, crop and delete.
 */
public final class Screenshots {
	private static final AtomicInteger IDS = new AtomicInteger();

	private static long pendingSince;
	private static long lastSize = -1;
	private static Path lastFile;

	private static Image cardImage;
	private static long cardUntil;
	private static boolean cardCopied;

	private Screenshots() {
	}

	public static Path folder() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
	}

	/** Newest first. */
	public static List<Path> list() {
		Path dir = folder();
		if (!Files.isDirectory(dir)) {
			return List.of();
		}
		try (Stream<Path> files = Files.list(dir)) {
			return files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
					.sorted(Comparator.comparingLong(Screenshots::modified).reversed())
					.toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	private static long modified(Path p) {
		try {
			return Files.getLastModifiedTime(p).toMillis();
		} catch (IOException e) {
			return 0;
		}
	}

	// ---------------------------------------------------------------- after F2

	/** Called when Minecraft starts taking a screenshot. */
	public static void expectNew() {
		pendingSince = System.currentTimeMillis() - 1000;
		lastFile = null;
		lastSize = -1;
	}

	public static void tick(Minecraft mc) {
		while (Keybinds.SCREENSHOTS.consumeClick()) {
			if (mc.gui.screen() == null) {
				mc.gui.setScreen(new com.nevin.twizkit.gui.ScreenshotGalleryScreen(null));
			}
		}
		if (pendingSince == 0) {
			return;
		}
		if (System.currentTimeMillis() - pendingSince > 15000) {
			pendingSince = 0;
			return;
		}
		List<Path> files = list();
		if (files.isEmpty() || modified(files.getFirst()) < pendingSince) {
			return;
		}
		Path file = files.getFirst();
		long size;
		try {
			size = Files.size(file);
		} catch (IOException e) {
			return;
		}
		// wait until the file has stopped growing (it is written on another thread)
		if (!file.equals(lastFile) || size != lastSize || size == 0) {
			lastFile = file;
			lastSize = size;
			return;
		}
		pendingSince = 0;
		onNewScreenshot(mc, file);
	}

	private static void onNewScreenshot(Minecraft mc, Path file) {
		var c = ConfigManager.get().screenshots;
		cardCopied = false;
		if (c.autoCopy) {
			copyToClipboard(file, ok -> cardCopied = ok);
		}
		if (c.preview) {
			loadImage(file, 256, 144, image -> {
				if (cardImage != null) {
					cardImage.close();
				}
				cardImage = image;
				cardUntil = System.currentTimeMillis() + c.previewSeconds * 1000L;
			});
		}
	}

	/** The small card in the bottom-right corner after taking a screenshot. */
	public static void renderCard(GuiGraphicsExtractor g, Minecraft mc) {
		if (cardImage == null || System.currentTimeMillis() > cardUntil) {
			return;
		}
		int w = 132;
		int imgH = Math.max(1, w * cardImage.height / Math.max(1, cardImage.width));
		int h = imgH + 30;
		int x = g.guiWidth() - w - 6;
		int y = g.guiHeight() - h - 40;
		g.fill(x - 3, y - 3, x + w + 3, y + h, 0xE0101010);
		g.fill(x - 3, y - 3, x + w + 3, y - 2, 0xFF5FD3BC);
		cardImage.draw(g, x, y, w, imgH);
		g.text(mc.font, "Screenshot saved", x, y + imgH + 4, 0xFFFFFFFF, false);
		String second = cardCopied ? "Copied to clipboard" : "Open: " + Keybinds.SCREENSHOTS.getTranslatedKeyMessage().getString();
		g.text(mc.font, second, x, y + imgH + 15, cardCopied ? 0xFF7CE38B : 0xFFA0A0A0, false);
	}

	// ---------------------------------------------------------------- images

	/** A picture uploaded as a texture so screens can draw it. */
	public static final class Image implements AutoCloseable {
		public final Identifier id;
		public final int width;
		public final int height;
		private final TextureResources texture;

		Image(Identifier id, TextureResources texture, int width, int height) {
			this.id = id;
			this.texture = texture;
			this.width = width;
			this.height = height;
		}

		public void draw(GuiGraphicsExtractor g, int x, int y, int w, int h) {
			g.blit(GuiPipeline.TEXTURED, id, x, y, 0, 0, w, h, width, height, width, height, 0xFFFFFFFF);
		}

		@Override
		public void close() {
			Minecraft.getInstance().getTextureManager().release(id);
			texture.close();
		}
	}

	/**
	 * Reads a PNG on a background thread, shrinks it to fit maxW x maxH (0 = full size) and hands
	 * the texture to the callback on the game thread.
	 */
	public static void loadImage(Path file, int maxW, int maxH, Consumer<Image> callback) {
		Util.backgroundExecutor().execute(() -> {
			try (InputStream in = Files.newInputStream(file)) {
				NativeImage full = NativeImage.read(in);
				NativeImage result = full;
				if (maxW > 0 && (full.getWidth() > maxW || full.getHeight() > maxH)) {
					double scale = Math.min((double) maxW / full.getWidth(), (double) maxH / full.getHeight());
					int w = Math.max(1, (int) (full.getWidth() * scale));
					int h = Math.max(1, (int) (full.getHeight() * scale));
					result = new NativeImage(w, h, false);
					full.resizeSubRectTo(0, 0, full.getWidth(), full.getHeight(), result);
					full.close();
				}
				NativeImage ready = result;
				Minecraft.getInstance().execute(() -> callback.accept(upload(ready)));
			} catch (Exception e) {
				TwizKit.LOGGER.warn("Could not load screenshot {}", file, e);
			}
		});
	}

	private static Image upload(NativeImage image) {
		try (image) {
			Identifier id = Identifier.fromNamespaceAndPath(TwizKit.ID, "screenshot/" + IDS.incrementAndGet());
			TextureResources texture = TextureResources.from2dImage(() -> "Screenshot " + id, image);
			Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
			return new Image(id, texture, image.getWidth(), image.getHeight());
		}
	}

	// ---------------------------------------------------------------- clipboard and crop

	/**
	 * Puts a PNG on the clipboard as a picture (paste straight into Discord). Minecraft itself can
	 * only copy text, so on Windows this asks PowerShell to do it in the background.
	 */
	public static void copyToClipboard(Path file, Consumer<Boolean> done) {
		if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
			done.accept(false);
			return;
		}
		String path = file.toAbsolutePath().toString().replace("'", "''");
		String script = "Add-Type -AssemblyName System.Windows.Forms,System.Drawing; "
				+ "$img = [System.Drawing.Image]::FromFile('" + path + "'); "
				+ "[System.Windows.Forms.Clipboard]::SetImage($img); $img.Dispose()";
		Thread thread = new Thread(() -> {
			try {
				Process process = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-STA", "-Command", script)
						.redirectErrorStream(true).start();
				process.getInputStream().transferTo(java.io.OutputStream.nullOutputStream());
				boolean ok = process.waitFor() == 0;
				Minecraft.getInstance().execute(() -> done.accept(ok));
			} catch (Exception e) {
				TwizKit.LOGGER.warn("Could not copy screenshot to the clipboard", e);
				Minecraft.getInstance().execute(() -> done.accept(false));
			}
		}, "TwizKit clipboard");
		thread.setDaemon(true);
		thread.start();
	}

	/** Saves part of a screenshot as a new file next to it ("name_crop.png") and returns that file. */
	public static Path saveCrop(Path file, int x, int y, int w, int h) throws IOException {
		try (InputStream in = Files.newInputStream(file); NativeImage full = NativeImage.read(in);
		     NativeImage crop = new NativeImage(w, h, false)) {
			full.copyRect(crop, x, y, 0, 0, w, h, false, false);
			String base = file.getFileName().toString().replaceAll("(?i)\\.png$", "");
			Path out = file.resolveSibling(base + "_crop.png");
			for (int i = 2; Files.exists(out); i++) {
				out = file.resolveSibling(base + "_crop" + i + ".png");
			}
			crop.writeToFile(out);
			return out;
		}
	}

	public static List<Path> snapshot() {
		return new ArrayList<>(list());
	}
}
