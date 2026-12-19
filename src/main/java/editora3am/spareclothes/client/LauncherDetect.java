package editora3am.spareclothes.client;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Detecta qual launcher está sendo usado olhando pastas e arquivos típicos.
 * TLauncher e SKLauncher só são consultados se a detecção for positiva.
 */
public final class LauncherDetect {
	public enum Kind {
		OFFICIAL,
		TLAUNCHER,
		SKLAUNCHER,
		UNKNOWN
	}

	private static Kind cached;
	private static boolean done;

	private LauncherDetect() {}

	public static Kind detect() {
		if (done) return cached;
		done = true;
		cached = scan();
		return cached;
	}

	public static boolean isTLauncher() {
		return detect() == Kind.TLAUNCHER;
	}

	public static boolean isSKLauncher() {
		return detect() == Kind.SKLAUNCHER;
	}

	private static Kind scan() {
		Path game = FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize();
		Path home = Path.of(System.getProperty("user.home", ""));
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String appdata = System.getenv("APPDATA");

		// TLauncher: TLauncherAdditional.json em versions/*, pasta .tlauncher, ou nome no path
		if (hasTLauncherMarker(game) || hasTLauncherMarker(home.resolve(".tlauncher"))) {
			return Kind.TLAUNCHER;
		}
		if (os.contains("win") && appdata != null) {
			if (hasTLauncherMarker(Path.of(appdata, ".tlauncher"))) return Kind.TLAUNCHER;
			if (hasTLauncherMarker(Path.of(appdata, ".minecraft"))) {
				// só confirma se tiver marker TL forte
				if (Files.isRegularFile(Path.of(appdata, ".minecraft", "TLauncher.jar"))
						|| Files.isDirectory(Path.of(appdata, "TLauncher"))) {
					return Kind.TLAUNCHER;
				}
			}
		}

		// SKLauncher: pastas .sklauncher / sklauncher / skprofiles
		if (hasSKMarker(game) || hasSKMarker(home.resolve(".sklauncher")) || hasSKMarker(home.resolve("sklauncher"))) {
			return Kind.SKLAUNCHER;
		}
		if (os.contains("win") && appdata != null) {
			if (hasSKMarker(Path.of(appdata, ".sklauncher"))
					|| hasSKMarker(Path.of(appdata, "sklauncher"))
					|| hasSKMarker(Path.of(appdata, ".minecraft", "skprofiles"))) {
				return Kind.SKLAUNCHER;
			}
		}
		if (os.contains("mac")) {
			Path mac = home.resolve("Library").resolve("Application Support");
			if (hasSKMarker(mac.resolve("sklauncher")) || hasSKMarker(mac.resolve(".sklauncher"))) {
				return Kind.SKLAUNCHER;
			}
		}

		// oficial: launcher_custom_skins.json ou launcher_profiles.json com Microsoft
		if (Files.isRegularFile(game.resolve("launcher_custom_skins.json"))
				|| Files.isRegularFile(game.resolve("launcher_skins.json"))
				|| Files.isRegularFile(game.resolve("launcher_profiles.json"))) {
			return Kind.OFFICIAL;
		}

		return Kind.UNKNOWN;
	}

	private static boolean hasTLauncherMarker(Path base) {
		if (base == null || !Files.isDirectory(base)) return false;
		if (Files.isRegularFile(base.resolve("TLauncher.jar"))) return true;
		if (Files.isDirectory(base.resolve(".tlauncher"))) return true;
		Path versions = base.resolve("versions");
		if (Files.isDirectory(versions)) {
			try (var stream = Files.list(versions)) {
				return stream.anyMatch(p -> Files.isRegularFile(p.resolve("TLauncherAdditional.json")));
			} catch (Exception ignored) {
				return false;
			}
		}
		return false;
	}

	private static boolean hasSKMarker(Path base) {
		if (base == null) return false;
		if (Files.isDirectory(base.resolve("skprofiles"))) return true;
		if (Files.isDirectory(base.resolve("sklauncher"))) return true;
		if (Files.isDirectory(base)) {
			String name = base.getFileName() != null ? base.getFileName().toString().toLowerCase(Locale.ROOT) : "";
			if (name.contains("sklauncher") || name.equals(".sklauncher")) return true;
		}
		return Files.isRegularFile(base.resolve("sklauncher.json"))
				|| Files.isRegularFile(base.resolve("SKlauncher.jar"));
	}
}
