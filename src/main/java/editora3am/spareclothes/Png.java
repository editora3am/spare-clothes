package editora3am.spareclothes;

/** validacao rapida de png de skin e de capa (so olha o cabecalho, nao decodifica). */
public final class Png {
	private Png() {}

	/** skin: 64x32 ou 64x64. */
	public static boolean isSkin(byte[] b) {
		if (!header(b)) return false;
		int w = u32(b, 16);
		int h = u32(b, 20);
		return w == 64 && (h == 32 || h == 64);
	}

	/** capa: 64x32 (mojang), 46x22 (optifine) ou 22x17 (formato antigo), em qualquer escala hd. */
	public static boolean isCape(byte[] b) {
		return header(b) && capeScale(u32(b, 16), u32(b, 20)) > 0;
	}

	/** fator de resolucao da capa (1 = normal, 2 = hd...), ou 0 se o tamanho nao e de capa. */
	public static int capeScale(int w, int h) {
		for (int k = 1; k <= 8; k++) {
			if (w == 64 * k && h == 32 * k) return k;
			if (w == 46 * k && h == 22 * k) return k;
			if (w == 22 * k && h == 17 * k) return k;
		}
		return 0;
	}

	private static boolean header(byte[] b) {
		if (b == null || b.length < 24) return false;
		// assinatura png
		if (b[0] != (byte) 0x89 || b[1] != 0x50 || b[2] != 0x4E || b[3] != 0x47) return false;
		if (b[4] != 0x0D || b[5] != 0x0A || b[6] != 0x1A || b[7] != 0x0A) return false;
		// ihdr em offset 8..21
		return b[12] == 'I' && b[13] == 'H' && b[14] == 'D' && b[15] == 'R';
	}

	private static int u32(byte[] b, int o) {
		return ((b[o] & 255) << 24) | ((b[o + 1] & 255) << 16) | ((b[o + 2] & 255) << 8) | (b[o + 3] & 255);
	}
}
