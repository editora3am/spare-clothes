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

/** a lista de skins, a que esta equipada e as acoes equip/undo. */
final class Library {
	record Entry(String id, String label, boolean slim, byte[] png, Identifier color, Identifier gray) {}

	private final List<Entry> entries = new ArrayList<>();
	/** o que o mod esta forcando agora, ja resolvido, para o mixin ler sem custo a cada quadro. */
	private Entry current;

	// ---------- leitura ----------

	List<Entry> entries() {
		return Collections.unmodifiableList(entries);
	}

	/** a skin equipada pelo mod (null se nenhuma). */
	Entry equipped() {
		return current;
	}

	boolean isEquipped(Entry e) {
		return e.id().equals(Cfg.d.skin);
	}

	/** o botao undo de uma skin so vale se ja houve algo equipado antes dela. */
	boolean canUndo(Entry e) {
		String t = Cfg.d.before.get(e.id());
		if (t == null) return false;
		return t.isEmpty() || find(t) != null;
	}

	// ---------- acoes ----------

	void equip(Entry e) {
		change(e.id());
	}

	void undo(Entry e) {
		if (!canUndo(e)) return;
		String t = Cfg.d.before.get(e.id());
		change(t.isEmpty() ? null : t);
	}

	private void change(String next) {
		String old = Cfg.d.skin;
		if (Objects.equals(old, next)) return;
		if (next != null) remember(next, old == null ? "" : old);
		Cfg.d.skin = next;
		current = resolve();
		Store.touch();
		Cfg.save();
		ClientNet.sendCurrent();
	}

	private static void remember(String key, String value) {
		Map<String, String> b = Cfg.d.before;
		b.remove(key);
		b.put(key, value);
		while (b.size() > 64) {
			Iterator<String> it = b.keySet().iterator();
			it.next();
			it.remove();
		}
	}

	// ---------- reconstrucao da lista ----------

	/** failed = a leitura da pasta falhou: mantem o que ja estava na lista em vez de esvaziar. */
	void rebuild(List<Sources.Raw> items, boolean failed) {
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
		// o que sobrou: se a leitura falhou, mantem; senao o arquivo sumiu e sai da lista
		for (Entry e : old.values()) {
			if (failed) {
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
		NativeImage color = Images.skin(r.png());
		NativeImage gray = Images.skin(r.png());
		if (color == null || gray == null) {
			if (color != null) color.close();
			if (gray != null) gray.close();
			return null;
		}
		Images.gray(gray);
		return new Entry(r.id(), r.label(), r.slim(), r.png(),
				Images.register(color), Images.register(gray));
	}

	private static void release(Entry e) {
		Images.release(e.color());
		Images.release(e.gray());
	}

	private Entry resolve() {
		return find(Cfg.d.skin);
	}

	Entry find(String id) {
		if (id == null) return null;
		for (Entry e : entries) {
			if (e.id().equals(id)) return e;
		}
		return null;
	}
}
