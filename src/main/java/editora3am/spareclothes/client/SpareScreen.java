package editora3am.spareclothes.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/** janela 176x166 com duas abas (skins e capas), lista com rolagem pela rodinha do mouse. */
public class SpareScreen extends Screen {
	private static final int W = 176;
	private static final int H = 166;

	// lista
	private static final int LIST_X = 8;
	private static final int LIST_Y = 22;
	private static final int LIST_W = 160;
	private static final int LIST_H = 136;
	private static final int ROW_H = 34;
	private static final int VISIBLE = LIST_H / ROW_H;
	private static final int BTN_W = 56;
	private static final int BTN_H = 14;
	private static final int ARROW = 14;

	// cores (cinza com relevo, no estilo do botao do jogo)
	private static final int OUTLINE = 0xFF000000;
	private static final int FACE = 0xFF6C6C6C;
	private static final int LIGHT = 0xFFA8A8A8;
	private static final int SHADE = 0xFF404040;
	private static final int WELL = 0xFF3A3A3A;
	private static final int WELL_EDGE = 0xFF8B8B8B;

	/** aba aberta: 0 = skins, 1 = capas. fica guardada entre uma abertura e outra. */
	private static int tab;

	private int scroll;
	/** pedido de redesenho feito dentro do clique de um botao: so roda no proximo tick, nao no meio do clique. */
	private boolean pendingRebuild;
	private int seen;

	public SpareScreen() {
		super(Component.literal("spare clothes"));
	}

	private Library lib() { return tab == 0 ? Store.SKINS : Store.CAPES; }
	private int left() { return (this.width - W) / 2; }
	private int top() { return (this.height - H) / 2; }
	private int count() { return lib().entries().size(); }
	private int maxScroll() { return Math.max(0, count() - VISIBLE); }
	private int rowY(int i) { return top() + LIST_Y + 2 + i * ROW_H; }

	private void goTab(int to) {
		if (tab == to) return;
		tab = to;
		scroll = 0;
		pendingRebuild = true;
	}

	@Override
	protected void init() {
		seen = Store.version();

		// titulo branco, centralizado no topo, com o nome da aba
		Component title = Component.literal(tab == 0 ? "skins" : "capes")
				.withStyle(ChatFormatting.WHITE);
		int tw = this.font.width(title);
		this.addRenderableWidget(new StringWidget(left() + (W - tw) / 2, top() + 7, tw, 9, title, this.font));

		// setas para trocar de aba: a da aba atual fica travada, so a outra funciona
		Button prev = Button.builder(Component.literal("<"), b -> goTab(0))
				.bounds(left() + LIST_X, top() + 4, ARROW, ARROW).build();
		prev.active = tab != 0;
		this.addRenderableWidget(prev);
		Button next = Button.builder(Component.literal(">"), b -> goTab(1))
				.bounds(left() + W - LIST_X - ARROW, top() + 4, ARROW, ARROW).build();
		next.active = tab != 1;
		this.addRenderableWidget(next);

		final Library lib = lib();
		List<Library.Entry> list = lib.entries();
		scroll = Math.max(0, Math.min(scroll, maxScroll()));

		if (list.isEmpty()) {
			String none = tab == 0 ? "nenhuma skin encontrada" : "nenhuma capa encontrada";
			Component c = Component.literal(Store.loading() ? "carregando..." : none);
			int cw = this.font.width(c);
			this.addRenderableWidget(new StringWidget(
					left() + LIST_X + (LIST_W - cw) / 2, top() + LIST_Y + 60, cw, 9, c, this.font));
			return;
		}

		for (int i = 0; i < VISIBLE; i++) {
			int idx = scroll + i;
			if (idx >= list.size()) break;
			final Library.Entry e = list.get(idx);
			boolean on = lib.isEquipped(e);
			boolean locked = on && lib.isLocked(e);
			int ry = rowY(i);
			int bx = left() + LIST_X + 92;

			Component label = Component.literal(fit(e.label(), 62));
			this.addRenderableWidget(new StringWidget(
					left() + LIST_X + 26, ry + (ROW_H - 9) / 2, this.font.width(label), 9, label, this.font));

			// equip fica bloqueado no item equipado, para nao repetir a mesma requisicao
			Button equip = Button.builder(Component.literal(on ? "equipped" : "equip"), b -> {
				lib.equip(e);
				pendingRebuild = true;
			}).bounds(bx, ry + 2, BTN_W, BTN_H).build();
			equip.active = !on;
			this.addRenderableWidget(equip);

			// capa de servico externo equipada (optifine...) fica trancada: so se remove no proprio servico
			Button undo = Button.builder(Component.literal(locked ? "locked" : "undo"), b -> {
				lib.undo(e);
				pendingRebuild = true;
			}).bounds(bx, ry + 18, BTN_W, BTN_H).build();
			undo.active = on && lib.canUndo(e);
			this.addRenderableWidget(undo);
		}
	}

	private String fit(String s, int max) {
		if (this.font.width(s) <= max) return s;
		while (s.length() > 1 && this.font.width(s + "..") > max) {
			s = s.substring(0, s.length() - 1);
		}
		return s + "..";
	}

	@Override
	public void tick() {
		super.tick();
		// a lista chegou (ou mudou) em segundo plano: redesenha
		if (pendingRebuild || seen != Store.version()) {
			pendingRebuild = false;
			this.rebuildWidgets();
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// a mesma tecla que abre (f10) fecha
		if (SpareClothesClient.openKey() != null && SpareClothesClient.openKey().matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		int max = maxScroll();
		if (max > 0 && scrollY != 0) {
			int next = Math.max(0, Math.min(max, scroll - (int) Math.signum(scrollY)));
			if (next != scroll) {
				scroll = next;
				if (this.minecraft != null) {
					this.minecraft.getSoundManager().play(
							SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.7F, 1.0F));
				}
				this.rebuildWidgets();
			}
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		super.extractBackground(g);
		int x = left();
		int y = top();
		// janela
		g.fill(x - 1, y - 1, x + W + 1, y + H + 1, OUTLINE);
		g.fill(x, y, x + W, y + H, FACE);
		g.fill(x, y, x + W, y + 1, LIGHT);
		g.fill(x, y, x + 1, y + H, LIGHT);
		g.fill(x, y + H - 1, x + W, y + H, SHADE);
		g.fill(x + W - 1, y, x + W, y + H, SHADE);
		// fundo da lista
		int lx = x + LIST_X;
		int ly = y + LIST_Y;
		g.fill(lx - 1, ly - 1, lx + LIST_W + 1, ly + LIST_H + 1, WELL_EDGE);
		g.fill(lx - 1, ly - 1, lx + LIST_W, ly + LIST_H, OUTLINE);
		g.fill(lx, ly, lx + LIST_W, ly + LIST_H, WELL);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);

		Library lib = lib();
		List<Library.Entry> list = lib.entries();
		for (int i = 0; i < VISIBLE; i++) {
			int idx = scroll + i;
			if (idx >= list.size()) break;
			Library.Entry e = list.get(idx);
			// cinza quando nao esta equipado; colorido so o equipado
			Identifier tex = lib.isEquipped(e) ? e.color() : e.gray();
			int x = left() + LIST_X + 4;
			int y = rowY(i) + (ROW_H - 16) / 2;
			if (tab == 0) {
				// rosto (8,8) e camada do chapeu (40,8), ampliados de 8x8 para 16x16
				g.blit(GuiPipeline.TEXTURED, tex, x, y, 8f, 8f, 16, 16, 8, 8, 64, 64);
				g.blit(GuiPipeline.TEXTURED, tex, x, y, 40f, 8f, 16, 16, 8, 8, 64, 64);
			} else {
				// frente da capa: 10x16 pixels a partir de (1,1) numa textura 64x32 (vezes a escala hd)
				int k = e.scale();
				g.blit(GuiPipeline.TEXTURED, tex, x + 3, y, (float) k, (float) k,
						10, 16, 10 * k, 16 * k, 64 * k, 32 * k);
			}
		}

		// barra de rolagem (so aparece quando tem mais itens do que cabe)
		int max = maxScroll();
		if (max > 0) {
			int tx = left() + LIST_X + LIST_W - 7;
			int ty = top() + LIST_Y + 2;
			int th = LIST_H - 4;
			g.fill(tx, ty, tx + 5, ty + th, 0xFF1E1E1E);
			int thumb = Math.max(12, th * VISIBLE / count());
			int off = (th - thumb) * scroll / max;
			g.fill(tx, ty + off, tx + 5, ty + off + thumb, WELL_EDGE);
			g.fill(tx, ty + off, tx + 4, ty + off + thumb - 1, 0xFFC6C6C6);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
