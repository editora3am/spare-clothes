package editora3am.spareclothes.client;

import com.mojang.blaze3d.platform.NativeImage;
import editora3am.spareclothes.Png;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** decodifica skins e capas, gera os icones cinza e registra texturas. */
final class Images {
	private static final AtomicInteger COUNTER = new AtomicInteger();

	private Images() {}

	/** true se as duas skins tem os mesmos pixels (o launcher pode regravar o png com bytes diferentes). */
	static boolean samePixels(byte[] a, byte[] b) {
		NativeImage x = skin(a);
		NativeImage y = skin(b);
		try {
			if (x == null || y == null) return false;
			if (x.getWidth() != y.getWidth() || x.getHeight() != y.getHeight()) return false;
			for (int j = 0; j < x.getHeight(); j++) {
				for (int i = 0; i < x.getWidth(); i++) {
					if (x.getPixel(i, j) != y.getPixel(i, j)) return false;
				}
			}
			return true;
		} finally {
			if (x != null) x.close();
			if (y != null) y.close();
		}
	}

	/** skin 64x64 pronta para uso, ou null se for invalida. */
	static NativeImage skin(byte[] png) {
		if (!Png.isSkin(png)) return null;
		try (InputStream in = new ByteArrayInputStream(png)) {
			NativeImage src = NativeImage.read(in);
			NativeImage img = src;
			if (src.getWidth() == 64 && src.getHeight() == 32) {
				img = new NativeImage(64, 64, true);
				for (int y = 0; y < 32; y++) {
					for (int x = 0; x < 64; x++) {
						img.setPixel(x, y, src.getPixel(x, y));
					}
				}
				src.close();
				flip(img, 4, 16, 16, 32, 4, 4);
				flip(img, 8, 16, 16, 32, 4, 4);
				flip(img, 0, 20, 24, 32, 4, 12);
				flip(img, 4, 20, 16, 32, 4, 12);
				flip(img, 8, 20, 8, 32, 4, 12);
				flip(img, 12, 20, 16, 32, 4, 12);
				flip(img, 44, 16, -8, 32, 4, 4);
				flip(img, 48, 16, -8, 32, 4, 4);
				flip(img, 40, 20, 0, 32, 4, 12);
				flip(img, 44, 20, -8, 32, 4, 12);
				flip(img, 48, 20, -16, 32, 4, 12);
				flip(img, 52, 20, -8, 32, 4, 12);
				opaque(img, 0, 0, 32, 16);
				opaque(img, 0, 16, 64, 32);
				opaque(img, 16, 48, 48, 64);
				return img;
			}
			if (src.getWidth() != 64 || src.getHeight() != 64) {
				src.close();
				return null;
			}
			// a cabeca base precisa ser opaca (regra do jogo)
			opaque(img, 0, 0, 32, 16);
			return img;
		} catch (Exception e) {
			return null;
		}
	}

	/**
	 * capa pronta para uso, sempre no formato 64x32 (vezes a escala hd), ou null se for invalida.
	 * as capas do optifine vem em 46x22 e as antigas em 22x17: sao coladas no canto de uma tela 64x32,
	 * que e o layout que o modelo da capa espera.
	 */
	static NativeImage cape(byte[] png) {
		if (!Png.isCape(png)) return null;
		try (InputStream in = new ByteArrayInputStream(png)) {
			NativeImage src = NativeImage.read(in);
			int w = src.getWidth();
			int h = src.getHeight();
			int k = Png.capeScale(w, h);
			if (k == 0) {
				src.close();
				return null;
			}
			if (w == 64 * k && h == 32 * k) return src;
			NativeImage img = new NativeImage(64 * k, 32 * k, true);
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					img.setPixel(x, y, src.getPixel(x, y));
				}
			}
			src.close();
			return img;
		} catch (Exception e) {
			return null;
		}
	}

	/** heuristica alex/slim quando a fonte nao diz o modelo: o canto do braco direito e transparente. */
	static boolean guessSlim(byte[] png) {
		if (!Png.isSkin(png)) return false;
		try (InputStream in = new ByteArrayInputStream(png)) {
			NativeImage img = NativeImage.read(in);
			boolean slim = img.getHeight() == 64
					&& clear(img, 54, 20) && clear(img, 55, 20)
					&& clear(img, 54, 31) && clear(img, 55, 31);
			img.close();
			return slim;
		} catch (Exception e) {
			return false;
		}
	}

	private static boolean clear(NativeImage img, int x, int y) {
		return ((img.getPixel(x, y) >>> 24) & 0xFF) == 0;
	}

	static void gray(NativeImage img) {
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				int c = img.getPixel(x, y);
				int avg = ((c & 0xFF) + ((c >> 8) & 0xFF) + ((c >> 16) & 0xFF)) / 3;
				img.setPixel(x, y, (c & 0xFF000000) | (avg << 16) | (avg << 8) | avg);
			}
		}
	}

	/**
	 * imagens originais, guardadas enquanto a textura existir. o jogo recria todas as texturas a cada
	 * recarga de recursos (troca de pacote, F3+T) e pede a imagem de novo: cada pedido recebe uma copia,
	 * porque o jogo fecha a imagem depois de enviar para a placa de video.
	 */
	private static final Map<Identifier, NativeImage> MASTERS = new ConcurrentHashMap<>();

	static Identifier register(NativeImage img) {
		Identifier id = Identifier.fromNamespaceAndPath(
				SpareClothesClient.MOD_ID, "tex/" + COUNTER.incrementAndGet());
		MASTERS.put(id, img);
		Minecraft.getInstance().getTextureManager().registerProvider(id, new TextureProvider2d() {
			@Override
			public TextureContents prepareState(ResourceManager rm, Identifier i) {
				NativeImage master = MASTERS.get(id);
				if (master == null || master.isClosed()) return TextureContents.createMissing();
				NativeImage copy = new NativeImage(master.getWidth(), master.getHeight(), true);
				copy.copyFrom(master);
				return new TextureContents(copy,
						new TextureMetadataSection(false, false, MipmapStrategy.AUTO, 0.0F));
			}
		});
		return id;
	}

	static void release(Identifier id) {
		if (id == null) return;
		Minecraft.getInstance().getTextureManager().release(id);
		NativeImage master = MASTERS.remove(id);
		if (master != null) master.close();
	}

	private static void flip(NativeImage img, int x, int y, int xo, int yo, int w, int h) {
		for (int yy = 0; yy < h; yy++) {
			for (int xx = 0; xx < w; xx++) {
				img.setPixel(x + xo + (w - 1 - xx), y + yo + yy, img.getPixel(x + xx, y + yy));
			}
		}
	}

	private static void opaque(NativeImage img, int x0, int y0, int x1, int y1) {
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) {
				img.setPixel(x, y, img.getPixel(x, y) | 0xFF000000);
			}
		}
	}
}
