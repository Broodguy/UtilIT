package dev.client.gui;

import dev.client.Keys;
import dev.client.config.ConfigStore;
import dev.client.module.Module;
import dev.client.module.Modules;
import dev.client.setting.BoolSetting;
import dev.client.setting.ChoiceSetting;
import dev.client.setting.ColorSetting;
import dev.client.setting.ListSetting;
import dev.client.setting.NumberSetting;
import dev.client.setting.Setting;
import java.awt.Color;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.Nullable;

/**
 * The module menu: modules with their switches on the left, the selected module's settings on the
 * right, grouped into cards. Rows are built from each module's settings, so modules never touch GUI code.
 */
public final class ClickGui extends Screen {
	private static final int ROW = 20, TAB = 24, CONTENT = 256, MIN_H = 214, CARD_PAD = 3, CARD_GAP = 6;
	private static final int BG = 0xF2121219, SIDEBG = 0xF20C0C11, CARD = 0x0EFFFFFF, TEXT = 0xFFE9E9F2, DIM = 0xFF8B8B9C, TRACK = 0xFF2A2A36;

	private static int selected;
	private final List<Module> modules = Modules.ALL;
	private final Map<Object, Row> rows = new IdentityHashMap<>();
	/** Where each row was drawn last frame, for mouse input. */
	private final List<Placed> placed = new ArrayList<>();
	private final long openedAt = System.nanoTime();
	private final float[] switchAnim;
	private long last = System.nanoTime();
	private float tabAnim = selected;
	private float scroll, scrollAnim;
	private @Nullable Placed dragging;
	private float alpha = 1f;
	private int side = 92, width_ = 340, height_ = MIN_H;

	private record Placed(Row row, int x, int y, int w, int h) {}

	public ClickGui() {
		super(Component.empty());
		this.switchAnim = new float[this.modules.size()];
		for (int i = 0; i < this.modules.size(); i++) {
			this.switchAnim[i] = this.modules.get(i).enabled() ? 1 : 0;
		}
	}

	// ---- rows ----

	private abstract static class Row {
		float hover;

		int height(ClickGui gui, int w) {
			return ROW;
		}

		abstract void draw(ClickGui gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt);

		/** Returns true to start dragging. */
		boolean click(ClickGui gui, double mx, double my, int x, int y, int w, int button) {
			return false;
		}

		void drag(double mx, double my, int x, int y, int w) {}
	}

	private static final class ToggleRow extends Row {
		final BoolSetting s;
		float anim;

		ToggleRow(BoolSetting s) {
			this.s = s;
			this.anim = s.on() ? 1 : 0;
		}

		@Override
		void draw(ClickGui gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
			this.anim = Draw.approach(this.anim, this.s.on() ? 1 : 0, 18, dt);
			gui.text(g, this.s.name(), x + 8, y + 6, Draw.lerp(DIM, TEXT, Math.max(this.anim, this.hover)));
			gui.switchAt(g, x + w - 30, y + 5, this.anim);
		}

		@Override
		boolean click(ClickGui gui, double mx, double my, int x, int y, int w, int button) {
			this.s.toggle();
			return false;
		}
	}

	/** All options visible as a segmented control. */
	private static final class ChoiceRow extends Row {
		final ChoiceSetting s;
		final List<String> options;
		float anim;

		ChoiceRow(ChoiceSetting s, List<String> options) {
			this.s = s;
			this.options = options;
			this.anim = s.index();
		}

		private float segWidth(ClickGui gui) {
			int widest = 0;
			for (String o : this.options) {
				widest = Math.max(widest, gui.font.width(o));
			}
			return widest + 12;
		}

		@Override
		void draw(ClickGui gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
			gui.text(g, this.s.name(), x + 8, y + 6, Draw.lerp(DIM, TEXT, this.hover));
			float sw = this.segWidth(gui);
			float x0 = x + w - 8 - sw * this.options.size();
			this.anim = Draw.approach(this.anim, this.s.index(), 20, dt);
			Draw.roundRect(g, x0, y + 3, x0 + sw * this.options.size(), y + 17, 4, gui.a(TRACK));
			Draw.roundRect(g, x0 + sw * this.anim + 1, y + 4, x0 + sw * (this.anim + 1) - 1, y + 16, 3, gui.a(Modules.THEME.accent()));
			for (int i = 0; i < this.options.size(); i++) {
				String o = this.options.get(i);
				float t = 1f - Math.min(1f, Math.abs(this.anim - i));
				gui.text(g, o, Math.round(x0 + sw * i + (sw - gui.font.width(o)) / 2f), y + 6, Draw.lerp(DIM, 0xFFFFFFFF, t));
			}
		}

		@Override
		boolean click(ClickGui gui, double mx, double my, int x, int y, int w, int button) {
			float sw = this.segWidth(gui);
			float x0 = x + w - 8 - sw * this.options.size();
			int i = (int) Math.floor((mx - x0) / sw);
			if (i >= 0 && i < this.options.size()) {
				this.s.set(this.options.get(i));
			} else if (mx < x0) {
				this.s.cycle();
			}
			return false;
		}
	}

	private static final class SliderRow extends Row {
		final NumberSetting s;
		float anim = -1;

		SliderRow(NumberSetting s) {
			this.s = s;
		}

		private float frac() {
			return (this.s.floatValue() - this.s.min()) / (this.s.max() - this.s.min());
		}

		@Override
		void draw(ClickGui gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
			this.anim = this.anim < 0 ? this.frac() : Draw.approach(this.anim, this.frac(), 22, dt);
			gui.text(g, this.s.name(), x + 8, y + 6, Draw.lerp(DIM, TEXT, this.hover));
			String val = this.s.display();
			gui.text(g, val, x + w - 8 - gui.font.width(val), y + 6, TEXT);
			float tx0 = x + w - 128, tx1 = x + w - 40, ty = y + 9f;
			Draw.roundRect(g, tx0, ty, tx1, ty + 3, 1.5f, gui.a(TRACK));
			Draw.roundRect(g, tx0, ty, tx0 + (tx1 - tx0) * this.anim, ty + 3, 1.5f, gui.a(Modules.THEME.accent()));
			Draw.circle(g, tx0 + (tx1 - tx0) * this.anim, ty + 1.5f, 3.5f + this.hover, gui.a(0xFFFFFFFF));
		}

		@Override
		boolean click(ClickGui gui, double mx, double my, int x, int y, int w, int button) {
			if (mx < x + w - 134) {
				return false;
			}
			this.drag(mx, my, x, y, w);
			return true;
		}

		@Override
		void drag(double mx, double my, int x, int y, int w) {
			float tx0 = x + w - 128, tx1 = x + w - 40;
			float f = (float) Math.clamp((mx - tx0) / (tx1 - tx0), 0, 1);
			this.s.set(this.s.min() + f * (this.s.max() - this.s.min()));
		}
	}

	/** Swatch that opens a hue strip below it. */
	private static final class ColorRow extends Row {
		private static final int SEGS = 60, WHITE = 4;
		final ColorSetting s;
		boolean open;
		float anim;

		ColorRow(ColorSetting s) {
			this.s = s;
		}

		@Override
		int height(ClickGui gui, int w) {
			return ROW + Math.round(14 * this.anim);
		}

		@Override
		void draw(ClickGui gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
			this.anim = Draw.approach(this.anim, this.open ? 1 : 0, 16, dt);
			gui.text(g, this.s.name(), x + 8, y + 6, Draw.lerp(DIM, TEXT, Math.max(this.hover, this.anim)));
			Draw.roundRect(g, x + w - 29, y + 4, x + w - 7, y + 16, 3f, gui.a(0xFF000000));
			Draw.roundRect(g, x + w - 28, y + 5, x + w - 8, y + 15, 2.5f, gui.a(this.s.argb()));
			if (this.anim > 0.02f) {
				float sx0 = x + 8, sx1 = x + w - 8, sy = y + ROW;
				for (int i = 0; i < SEGS; i++) {
					int col = i >= SEGS - WHITE ? 0xFFFFFFFF : 0xFF000000 | Color.HSBtoRGB(i / (float) SEGS, 0.72f, 1f);
					float a0 = sx0 + (sx1 - sx0) * i / SEGS, a1 = sx0 + (sx1 - sx0) * (i + 1) / SEGS;
					Draw.rect(g, a0, sy, a1 + 0.3f, sy + 8 * this.anim, gui.a(Draw.alpha(col, this.anim)));
				}
			}
		}

		@Override
		boolean click(ClickGui gui, double mx, double my, int x, int y, int w, int button) {
			if (my < y + ROW) {
				this.open = !this.open;
				return false;
			}
			this.drag(mx, my, x, y, w);
			return true;
		}

		@Override
		void drag(double mx, double my, int x, int y, int w) {
			if (!this.open) {
				return;
			}
			float f = (float) Math.clamp((mx - (x + 8)) / (w - 16), 0, 0.9999);
			int seg = (int) (f * SEGS);
			this.s.set(seg >= SEGS - WHITE ? 0xFFFFFFFF : 0xFF000000 | Color.HSBtoRGB(f, 0.72f, 1f));
		}
	}

	/** Related switches as chips that wrap onto more lines when needed. */
	private static final class ChipsRow extends Row {
		private static final int H = 14, GAP = 4;
		final Module.Chips chips;
		final float[] anim;
		final List<float[]> boxes = new ArrayList<>();

		ChipsRow(Module.Chips chips) {
			this.chips = chips;
			this.anim = new float[chips.chips().size()];
			for (int i = 0; i < this.anim.length; i++) {
				this.anim[i] = chips.chips().get(i).setting().on() ? 1 : 0;
			}
		}

		private void layout(Font font, int x, int y, int w) {
			this.boxes.clear();
			float cx = x + 6, cy = y + 3;
			for (Module.Chip c : this.chips.chips()) {
				float cw = font.width(c.setting().name()) + 16;
				if (cx + cw > x + w - 6 && cx > x + 6) {
					cx = x + 6;
					cy += H + GAP;
				}
				this.boxes.add(new float[] {cx, cy, cx + cw, cy + H});
				cx += cw + GAP;
			}
		}

		@Override
		int height(ClickGui gui, int w) {
			this.layout(gui.font, 0, 0, w);
			return this.boxes.isEmpty() ? ROW : Math.round(this.boxes.getLast()[3]) + 3;
		}

		@Override
		void draw(ClickGui gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
			this.layout(gui.font, x, y, w);
			int accent = Modules.THEME.accent();
			for (int i = 0; i < this.boxes.size(); i++) {
				Module.Chip c = this.chips.chips().get(i);
				float[] b = this.boxes.get(i);
				this.anim[i] = Draw.approach(this.anim[i], c.setting().on() ? 1 : 0, 18, dt);
				float t = this.anim[i];
				int col = c.color() == 0 ? accent : c.color();
				boolean over = mx >= b[0] && mx < b[2] && my >= b[1] && my < b[3];
				Draw.roundRect(g, b[0], b[1], b[2], b[3], 4, gui.a(Draw.lerp(over ? 0x1CFFFFFF : 0x10FFFFFF, Draw.withAlpha(col, 0x30), t)));
				Draw.circle(g, b[0] + 7, b[1] + 7, 2.2f, gui.a(Draw.lerp(0xFF4A4A58, col, t)));
				gui.text(g, c.setting().name(), Math.round(b[0] + 12), Math.round(b[1] + 3), Draw.lerp(DIM, TEXT, Math.max(t, over ? 0.5f : 0)));
			}
		}

		@Override
		boolean click(ClickGui gui, double mx, double my, int x, int y, int w, int button) {
			this.layout(gui.font, x, y, w);
			for (int i = 0; i < this.boxes.size(); i++) {
				float[] b = this.boxes.get(i);
				if (mx >= b[0] && mx < b[2] && my >= b[1] && my < b[3]) {
					this.chips.chips().get(i).setting().toggle();
				}
			}
			return false;
		}
	}

	/** One entry of a list setting: dot, name, detail; click to hide/show, × to remove. */
	private static final class EntryRow extends Row {
		final ListSetting.Entry e;

		EntryRow(ListSetting.Entry e) {
			this.e = e;
		}

		@Override
		void draw(ClickGui gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
			float a = this.e.shown() ? 1f : 0.35f;
			Draw.dot(g, x + 11, y + 10, 2.6f, gui.a(Draw.alpha(this.e.color(), a)));
			gui.text(g, this.e.label(), x + 20, y + 6, Draw.alpha(Draw.lerp(DIM, TEXT, Math.max(a, this.hover) * a), 1f));
			String d = this.e.detail();
			gui.text(g, d, x + w - 24 - gui.font.width(d), y + 6, Draw.alpha(DIM, 0.5f + 0.5f * a));
			boolean overX = mx >= x + w - 18 && mx < x + w - 4 && my >= y && my < y + ROW;
			int xc = overX ? 0xFFFF4D5E : Draw.alpha(DIM, this.hover);
			Draw.line(g, x + w - 14, y + 7, x + w - 8, y + 13, 1.2f, gui.a(xc));
			Draw.line(g, x + w - 14, y + 13, x + w - 8, y + 7, 1.2f, gui.a(xc));
		}

		@Override
		boolean click(ClickGui gui, double mx, double my, int x, int y, int w, int button) {
			if (mx >= x + w - 18) {
				this.e.remove();
			} else {
				this.e.toggleShown();
			}
			return false;
		}
	}

	private Row rowFor(Object o) {
		return this.rows.computeIfAbsent(o, k -> switch (k) {
			case BoolSetting b -> new ToggleRow(b);
			case NumberSetting n -> new SliderRow(n);
			case ColorSetting c -> new ColorRow(c);
			case ChoiceSetting c -> new ChoiceRow(c, choiceOptions(c));
			case Module.Chips c -> new ChipsRow(c);
			case ListSetting.Entry e -> new EntryRow(e);
			default -> throw new IllegalArgumentException("No menu row for " + k);
		});
	}

	private static List<String> choiceOptions(ChoiceSetting c) {
		List<String> out = new ArrayList<>();
		String start = c.get();
		do {
			out.add(c.get());
			c.cycle();
		} while (!c.get().equals(start));
		return out;
	}

	/** The rows of a card that are visible now (list settings expand into one row per entry). */
	private List<Row> cardRows(List<Object> card) {
		List<Row> out = new ArrayList<>();
		for (Object o : card) {
			if (o instanceof Setting<?> s && !s.visible()) {
				continue;
			}
			if (o instanceof ListSetting list) {
				for (ListSetting.Entry e : list.entries()) {
					out.add(this.rowFor(e));
				}
			} else {
				out.add(this.rowFor(o));
			}
		}
		return out;
	}

	// ---- shared drawing ----

	int a(int color) {
		return Draw.alpha(color, this.alpha);
	}

	void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
		if (this.alpha > 0.1f) {
			g.text(this.font, s, x, y, this.a(color), false);
		}
	}

	void switchAt(GuiGraphicsExtractor g, float x, float y, float t) {
		Draw.roundRect(g, x, y, x + 22, y + 10, 5f, this.a(Draw.lerp(TRACK, Modules.THEME.accent(), t)));
		Draw.circle(g, x + 5 + 12 * t, y + 5, 3.6f, this.a(0xFFFFFFFF));
	}

	private int left() {
		return (this.width - this.width_) / 2;
	}

	private int top() {
		return (this.height - this.height_) / 2;
	}

	private int contentX() {
		return this.left() + this.side + 8;
	}

	private int contentW() {
		return this.width_ - this.side - 16;
	}

	@Override
	protected void init() {
		int longest = 0;
		for (Module m : this.modules) {
			longest = Math.max(longest, this.font.width(m.name()));
		}
		// name starts at +14, switch is 22 wide 12 from the edge, 8 between them
		this.side = Math.max(92, 14 + longest + 8 + 22 + 12);
		this.width_ = this.side + CONTENT;
		this.height_ = Math.max(MIN_H, 16 + this.modules.size() * TAB);
		selected = Math.min(selected, this.modules.size() - 1);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		this.extractBlurredBackground(g);
		g.fill(0, 0, this.width, this.height, Draw.alpha(0x70000000, Draw.ease((System.nanoTime() - this.openedAt) / 1.8e8f)));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - this.last) / 1e9f);
		this.last = now;
		float open = Draw.ease((now - this.openedAt) / 1.8e8f);
		this.alpha = open;
		int accent = Modules.THEME.accent();
		int x = this.left(), y = this.top(), w = this.width_, h = this.height_;
		int mx = g.mouseX(), my = g.mouseY();

		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		float s = 0.94f + 0.06f * open;
		pose.translate(this.width / 2f, this.height / 2f);
		pose.scale(s, s);
		pose.translate(-this.width / 2f, -this.height / 2f);

		for (int i = 1; i <= 6; i++) {
			Draw.roundRect(g, x - i, y - i + 2, x + w + i, y + h + i + 2, 6 + i, this.a(Draw.withAlpha(0, 14)));
		}
		Draw.roundRect(g, x, y, x + w, y + h, 6, this.a(BG));
		Draw.roundRect(g, x, y, x + this.side, y + h, 6, this.a(SIDEBG));
		Draw.rect(g, x + this.side - 6, y, x + this.side, y + h, this.a(SIDEBG));
		Draw.rect(g, x + this.side, y + 8, x + this.side + 1, y + h - 8, this.a(0x14FFFFFF));

		// sidebar
		this.tabAnim = Draw.approach(this.tabAnim, selected, 18, dt);
		int tabY = y + 8;
		float hy = tabY + this.tabAnim * TAB;
		Draw.roundRect(g, x + 6, hy, x + this.side - 6, hy + 22, 4, this.a(0x16FFFFFF));
		Draw.roundRect(g, x + 6, hy + 6, x + 8, hy + 16, 1, this.a(accent));
		for (int i = 0; i < this.modules.size(); i++) {
			Module m = this.modules.get(i);
			float d = 1f - Math.min(1f, Math.abs(this.tabAnim - i));
			int ty = tabY + i * TAB;
			float on = 0;
			if (m.toggleable()) {
				this.switchAnim[i] = Draw.approach(this.switchAnim[i], m.enabled() ? 1 : 0, 16, dt);
				on = this.switchAnim[i];
				this.switchAt(g, x + this.side - 34, ty + 6, on);
			}
			int col = Draw.lerp(DIM, TEXT, Math.max(d, on * 0.8f));
			this.text(g, m.name(), x + 14, ty + 7, on > 0.5f ? Draw.lerp(col, accent, 0.35f) : col);
		}

		// settings, in cards
		int cx = this.contentX(), cw = this.contentW(), cy0 = y + 8, ch = h - 16;
		Module m = this.modules.get(selected);
		List<List<Row>> cards = new ArrayList<>();
		int total = 0;
		for (List<Object> card : m.cards()) {
			List<Row> rs = this.cardRows(card);
			if (rs.isEmpty()) {
				continue;
			}
			cards.add(rs);
			total += CARD_PAD * 2 + CARD_GAP;
			for (Row r : rs) {
				total += r.height(this, cw);
			}
		}
		this.scroll = Math.clamp(this.scroll, 0, Math.max(0, total - CARD_GAP - ch));
		this.scrollAnim = Draw.approach(this.scrollAnim, this.scroll, 20, dt);
		this.placed.clear();
		g.enableScissor(cx, cy0, cx + cw, cy0 + ch);
		int ry = cy0 - Math.round(this.scrollAnim);
		for (List<Row> rs : cards) {
			int cardH = CARD_PAD * 2;
			for (Row r : rs) {
				cardH += r.height(this, cw);
			}
			Draw.roundRect(g, cx, ry, cx + cw, ry + cardH, 5, this.a(CARD));
			int yy = ry + CARD_PAD;
			for (Row r : rs) {
				int rh = r.height(this, cw);
				boolean over = mx >= cx && mx < cx + cw && my >= yy && my < yy + rh && my >= cy0 && my < cy0 + ch;
				r.hover = Draw.approach(r.hover, over || (this.dragging != null && this.dragging.row == r) ? 1 : 0, 20, dt);
				if (r.hover > 0.01f && !(r instanceof ChipsRow)) {
					Draw.roundRect(g, cx + 2, yy, cx + cw - 2, yy + rh, 4, this.a(Draw.alpha(0x0CFFFFFF, r.hover)));
				}
				r.draw(this, g, cx, yy, cw, mx, my, dt);
				this.placed.add(new Placed(r, cx, yy, cw, rh));
				yy += rh;
			}
			ry += cardH + CARD_GAP;
		}
		g.disableScissor();
		pose.popMatrix();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		double mx = e.x(), my = e.y();
		int x = this.left(), y = this.top();
		for (int i = 0; i < this.modules.size(); i++) {
			int ty = y + 8 + i * TAB;
			if (mx >= x + 6 && mx < x + this.side - 6 && my >= ty && my < ty + 22) {
				Module m = this.modules.get(i);
				boolean onSwitch = mx >= x + this.side - 38;
				if (m.toggleable() && (onSwitch || e.isRightMouse() || m.settings().stream().noneMatch(Setting::visible))) {
					m.toggle();
					ConfigStore.save();
				}
				if (!e.isRightMouse() && !onSwitch && selected != i) {
					selected = i;
					this.scroll = 0;
					this.scrollAnim = 0;
				}
				return true;
			}
		}
		int cy0 = y + 8, ch = this.height_ - 16;
		if (my < cy0 || my >= cy0 + ch) {
			return super.mouseClicked(e, doubleClick);
		}
		for (Placed p : this.placed) {
			if (mx >= p.x && mx < p.x + p.w && my >= p.y && my < p.y + p.h) {
				if (p.row.click(this, mx, my, p.x, p.y, p.w, e.button())) {
					this.dragging = p;
				}
				ConfigStore.save();
				return true;
			}
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (this.dragging != null) {
			for (Placed p : this.placed) {
				if (p.row == this.dragging.row) {
					p.row.drag(e.x(), e.y(), p.x, p.y, p.w);
					break;
				}
			}
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (this.dragging != null) {
			this.dragging = null;
			ConfigStore.save();
		}
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		this.scroll -= (float) sy * 18f;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (Keys.menu.matches(e)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void removed() {
		ConfigStore.save();
	}
}
