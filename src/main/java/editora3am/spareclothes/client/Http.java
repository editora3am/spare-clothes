package editora3am.spareclothes.client;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

/**
 * unico ponto de rede do mod: so https (exceto o servidor de capas do optifine, que so atende em http
 * em alguns casos), hosts permitidos, sem seguir redirecionamentos.
 * o token da conta so sai daqui para api.minecraftservices.com, nunca para outro host.
 */
final class Http {
	private static final String MOJANG_API = "api.minecraftservices.com";
	private static final String OPTIFINE = "s.optifine.net";

	private static final HttpClient CLIENT = HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.NEVER)
			.connectTimeout(Duration.ofSeconds(8))
			.build();

	private Http() {}

	private static boolean allowed(URI u) {
		if (u.getHost() == null) return false;
		String h = u.getHost().toLowerCase(Locale.ROOT);
		if ("http".equals(u.getScheme())) return h.equals(OPTIFINE);
		if (!"https".equals(u.getScheme())) return false;
		return h.equals(MOJANG_API)
				|| h.equals("api.mojang.com")
				|| h.equals("sessionserver.mojang.com")
				|| h.equals("textures.minecraft.net")
				|| h.equals(OPTIFINE)
				|| h.equals("tlauncher.org")
				|| h.endsWith(".tlauncher.org");
	}

	/** baixa bytes. retorna null em 404/204; lanca em outros erros. */
	static byte[] get(String url, int max) throws IOException, InterruptedException {
		return request("GET", url, null, null, null, max);
	}

	static String text(String url) throws IOException, InterruptedException {
		byte[] b = get(url, 200_000);
		return b == null ? null : new String(b, StandardCharsets.UTF_8);
	}

	/**
	 * requisicao generica. token (se houver) vai como bearer e so para a api da mojang.
	 * em GET, 404 e 204 retornam null; em outros metodos, 204 retorna um array vazio.
	 */
	static byte[] request(String method, String url, String token, String contentType, byte[] body, int max)
			throws IOException, InterruptedException {
		// http vira https, menos no servidor do optifine
		if (url.startsWith("http://") && !url.startsWith("http://" + OPTIFINE + "/")) {
			url = "https://" + url.substring(7);
		}
		URI u = URI.create(url);
		if (!allowed(u)) throw new IOException("servidor nao permitido: " + u.getHost());

		HttpRequest.Builder b = HttpRequest.newBuilder(u)
				.timeout(Duration.ofSeconds(12))
				.header("User-Agent", "spareclothes/2.2");
		if (token != null) {
			if (!MOJANG_API.equalsIgnoreCase(u.getHost())) throw new IOException("o token so vai para a mojang");
			b.header("Authorization", "Bearer " + token);
		}
		if (contentType != null) b.header("Content-Type", contentType);
		b.method(method, body == null
				? HttpRequest.BodyPublishers.noBody()
				: HttpRequest.BodyPublishers.ofByteArray(body));

		HttpResponse<InputStream> res = CLIENT.send(b.build(), HttpResponse.BodyHandlers.ofInputStream());
		try (InputStream in = res.body()) {
			int code = res.statusCode();
			boolean get = "GET".equals(method);
			if (code == 404 && get) return null;
			if (code == 204) return get ? null : new byte[0];
			if (code < 200 || code >= 300) throw new IOException("http " + code + " em " + u.getHost());
			byte[] data = in.readNBytes(max + 1);
			if (data.length > max) throw new IOException("resposta grande demais de " + u.getHost());
			return data;
		}
	}
}
