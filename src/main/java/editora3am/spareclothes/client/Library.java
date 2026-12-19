package editora3am.spareclothes.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * uma lista (skins ou capas), o que esta equipado nela e as acoes equip/undo.
 * as duas listas usam a mesma logica; so muda onde cada uma guarda o estado no config.
 */
final class Library {
	/** locked: capa de servico externo (nao da para remover pelo mod). scale: resolucao da capa (1 = normal). */
	record Entry(String id, String label, boolean slim, boolean locked, byte[] png,
				 Identifier color, Identifier gray, int scale) {}

	static final String NONE = "none";

	private final boolean cape;
	private final List<Entry> entries = new ArrayList<>();
	/** o que o mod esta forcando agora, ja resolvido, para o mixin ler sem custo a cada quadro. */
	private Entry current;

	Library(boolean cape) {
		this.cape = cape;
	}

	// ---------- leitura ----------

	List<Entry> entries() {
		return Collections.unmodifiableList(entries);
	}

	/** skin: a skin equipada pelo mod. capa: a capa que o mod esta forcando (null se nenhuma). */
	Entry equipped() {
		return current;
	}

	/** capa: 0 = nao mexe, 1 = esconde, 2 = mostra a equipada. skins: sempre 0. */
	int mode() {
		if (!cape) return 0;
		String c = Cfg.d.cape;
		if (c == null) return 0;
		if (c.equals(NONE)) return 1;
		return current != null ? 2 : 0;
	}

	/** capa que vale agora: a escolhida no mod ou, sem escolha, a que o jogo mostra normalmente. */
	String effectiveCape() {
		return Cfg.d.cape != null ? Cfg.d.cape : Store.baselineCape;
	}

	boolean isEquipped(Entry e) {
		return e.id().equals(cape ? effectiveCape() : (Cfg.d.skin != null ? Cfg.d.skin : Store.baselineSkin));
	}

	/** capa de servico externo equipada: o botao undo fica trancado. */
	boolean isLocked(Entry e) {
		return cape && e.locked();
	}

	/** o botao undo de um item so vale se ja houve algo equipado antes dele. */
	boolean canUndo(Entry e) {
		if (isLocked(e)) return false;
		String t = before().get(e.id());
		if (t == null) return false;
		return t.isEmpty() || t.equals(NONE) || find(t) != null;
	}

	// ---------- acoes ----------

	void equip(Entry e) {
		if (cape) {
			changeCape(e.id());
		} else {
			changeSkin(e.id());
		}
	}

	/** passa a usar o que a conta ja tem (mudou no launcher), sem gravar nada de volta na conta. */
	void adopt(String id) {
		if (Objects.equals(id, cape ? Cfg.d.cape : Cfg.d.skin)) return;
		if (cape) {
			Cfg.d.cape = id;
		} else {
			Cfg.d.skin = id;
		}
		current = resolve();
		Store.touch();
		Cfg.save();
		ClientNet.sendCurrent();
	}

	void undo(Entry e) {
		if (!canUndo(e)) return;
		String t = before().get(e.id());
		if (cape) {
			changeCape(t.isEmpty() ? NONE : t);
		} else {
			changeSkin(t.isEmpty() ? null : t);
		}
	}

	private void changeSkin(String next) {
		String old = Cfg.d.skin;
		if (Objects.equals(old, next)) return;
		if (next != null) remember(Cfg.d.before, next, old == null ? "" : old);
		Cfg.d.skin = next;
		current = resolve();
		Store.touch();
		Cfg.save();
		ClientNet.sendCurrent();

		// grava na conta, para o launcher mostrar a mesma skin selecionada
		if (next != null) {
			if (current != null) Account.pushSkin(current.png(), current.slim());
		} else {
			Account.restoreSkin();
		}
	}

	private void changeCape(String next) {
		String old = effectiveCape();
		if (Objects.equals(old, next)) return;
		if (!next.equals(NONE)) remember(Cfg.d.capeBefore, next, old);
		Cfg.d.cape = next;
		current = resolve();
		Store.touch();
		Cfg.save();
		ClientNet.sendCurrent();

		// so capas da mojang e "sem capa" mexem na conta; capa de servico externo e so local
		if (next.startsWith("mojang:")) {
			Account.pushCape(next.substring(7));
		} else if (next.equals(NONE)) {
			Account.pushCape(null);
		}
	}

	private static void remember(Map<String, String> b, String key, String value) {
		b.remove(key);
		b.put(key, value);
		while (b.size() > 64) {
			Iterator<String> it = b.keySet().iterator();
			it.next();
			it.remove();
		}
	}

	private Map<String, String> before() {
		return cape ? Cfg.d.capeBefore : Cfg.d.before;
	}

	// ---------- reconstrucao da lista ----------

	void rebuild(List<Sources.Raw> items, Set<String> failed) {
		Map<String, Entry> old = new HashMap<>();
		for (Entry e : entries) old.put(e.id(), e);

		List<Entry> next = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (Sources.Raw r : items) {
			if (!seen.add(r.id())) continue;
			Entry prev = old.remove(r.id());
			if (prev != null && Arrays.equals(prev.png(), r.png())
					&& prev.label().equals(r.label()) && prev.slim() == r.slim()) {
				next.add(prev);
				continue;
			}
			if (prev != null) release(prev);
			Entry made = make(r);
			if (made != null) next.add(made);
		}
		// o que sobrou: se a fonte falhou, mantem; senao o item sumiu e sai da lista
		for (Entry e : old.values()) {
			if (failed(failed, e.id())) {
				next.add(e);
			} else {
				release(e);
			}
		}
		entries.clear();
		entries.addAll(next);
		current = resolve();
	}

	private Entry make(Sources.Raw r) {
		NativeImage color = decode(r.png());
		NativeImage gray = decode(r.png());
		if (color == null || gray == null) {
			if (color != null) color.close();
			if (gray != null) gray.close();
			return null;
		}
		// a largura tem que ser lida antes de registrar: depois a textura e dona da imagem
		int scale = cape ? Math.max(1, color.getWidth() / 64) : 1;
		Images.gray(gray);
		return new Entry(r.id(), r.label(), r.slim(), r.locked(), r.png(),
				Images.register(color), Images.register(gray), scale);
	}

	private NativeImage decode(byte[] png) {
		return cape ? Images.cape(png) : Images.skin(png);
	}

	private static void release(Entry e) {
		Images.release(e.color());
		Images.release(e.gray());
	}

	private static boolean failed(Set<String> f, String id) {
		for (String p : f) {
			if (id.equals(p) || (p.endsWith(":") && id.startsWith(p))) return true;
		}
		return false;
	}

	private Entry resolve() {
		String id = cape ? Cfg.d.cape : Cfg.d.skin;
		if (id == null || id.equals(NONE)) return null;
		return find(id);
	}

	Entry find(String id) {
		if (id == null) return null;
		for (Entry e : entries) {
			if (e.id().equals(id)) return e;
		}
		return null;
	}
}
