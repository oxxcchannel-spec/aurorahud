package kz.alish.aurorahud.extras;

import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Скриншот (F2) сразу попадает в буфер обмена — вставляй Ctrl+V в Discord/Telegram.
 * Игра работает без AWT, поэтому картинку кладём в буфер системными средствами (PowerShell / osascript / xclip).
 */
public final class ScreenshotClipboard {
	private static long lastSeen = -1;
	private static int tick;

	private ScreenshotClipboard() {
	}

	public static void tick(Minecraft mc) {
		if (++tick % 5 != 0) return;
		var st = ExtrasFx.settings;
		Path dir = mc.gameDirectory.toPath().resolve("screenshots");
		Path newest = null;
		long newestTime = -1;
		try {
			if (Files.isDirectory(dir)) {
				try (var s = Files.list(dir)) {
					for (Path p : (Iterable<Path>) s::iterator) {
						if (!p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) continue;
						long t = Files.getLastModifiedTime(p).toMillis();
						if (t > newestTime) {
							newestTime = t;
							newest = p;
						}
					}
				}
			}
		} catch (Exception ignored) {
		}
		if (lastSeen < 0) {
			lastSeen = Math.max(newestTime, 0);
			return;
		}
		if (newest == null || newestTime <= lastSeen) return;
		lastSeen = newestTime;
		if (st == null || !st.screenshotClipboard.on()) return;
		Path shot = newest;
		Thread t = new Thread(() -> {
			// файл может ещё дописываться — немного подождать
			try {
				Thread.sleep(300);
			} catch (InterruptedException ignored) {
			}
			boolean ok = copy(shot);
			mc.execute(() -> mc.gui.hud.setOverlayMessage(Component.literal(ok ? "📋 Скриншот скопирован — вставляй Ctrl+V" : "Скриншот сохранён (в буфер скопировать не получилось)"), false));
		}, "Aurora screenshot clipboard");
		t.setDaemon(true);
		t.start();
	}

	private static boolean copy(Path p) {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String path = p.toAbsolutePath().toString();
		try {
			ProcessBuilder pb;
			if (os.contains("win")) {
				String ps = "Add-Type -AssemblyName System.Windows.Forms,System.Drawing; "
						+ "$b = New-Object System.Drawing.Bitmap('" + path.replace("'", "''") + "'); "
						+ "[System.Windows.Forms.Clipboard]::SetDataObject($b, $true); $b.Dispose()";
				pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-STA", "-WindowStyle", "Hidden", "-Command", ps);
			} else if (os.contains("mac")) {
				pb = new ProcessBuilder("osascript", "-e", "set the clipboard to (read (POSIX file \"" + path.replace("\"", "\\\"") + "\") as «class PNGf»)");
			} else {
				pb = new ProcessBuilder("sh", "-c", "xclip -selection clipboard -t image/png -i \"$0\" || wl-copy --type image/png < \"$0\"", path);
			}
			pb.redirectErrorStream(true);
			Process pr = pb.start();
			pr.getInputStream().readAllBytes();
			return pr.waitFor() == 0;
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Скриншот в буфер: {}", e.toString());
			return false;
		}
	}
}
