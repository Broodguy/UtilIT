package dev.utilit.gui;

import dev.utilit.config.ConfigStore;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import dev.utilit.setting.BoolSetting;
import dev.utilit.setting.ChoiceSetting;
import dev.utilit.setting.ColorSetting;
import dev.utilit.setting.ListSetting;
import dev.utilit.setting.NumberSetting;
import dev.utilit.setting.Setting;
import java.awt.Color;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

/**
 * A module's settings as scrollable cards of rows. Used by the menu and by the HUD editor, so both
 * show settings the same way. Rows are built from the module's settings; modules never touch GUI code.
 */
public final class SettingsPanel {
	static final int ROW = 20, CARD_PAD = 3, CARD_GAP = 6;
	static final int CARD = 0x0EFFFFFF, TEXT = 0xFFE9E9F2, DIM = 0xFF8B8B9C, TRACK = 0xFF2A2A36;

	final Font font;
	/** Fade of everything drawn, set by the owning screen. */
	float alpha = 1f;
	private final Map<Object, Row> rows = new IdentityHashMap<>();
	/** Where each row was drawn last frame, for mouse input. */
	private final List<Placed> placed = new ArrayList<>();
	private float scroll, scrollAnim;
	private @Nullable Placed dragging;
	private int clipX, clipY, clipW, clipH;

	private record Placed(Row row, int x, int y, int w, int h) {}

	public SettingsPanel(Font font) {
		this.font = font;
	}

	// ---- rows ----

	abstract static class Row {
		float hover;

		int height(SettingsPanel gui, int w) {
			return ROW;
		}

		abstract void draw(SettingsPanel gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt);

		/** Returns true to start dragging. */
		boolean click(SettingsPanel gui, double mx, double my, int x, int y, int w, int button) {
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
		void draw(SettingsPanel gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
			this.anim = Draw.approach(this.anim, this.s.on() ? 1 : 0, 18, dt);
			gui.text(g, this.s.name(), x + 8, y + 6, Draw.lerp(DIM, TEXT, Math.max(this.anim, this.hover)));
			gui.switchAt(g, x + w - 30, y + 5, this.anim);
		}

		@Override
		boolean click(SettingsPanel gui, double mx, double my, int x, int y, int w, int button) {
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

		private float segWidth(SettingsPanel gui) {
			int widest = 0;
			for (String o : this.options) {
				widest = Math.max(widest, gui.font.width(o));
			}
			return widest + 12;
		}

		@Override
		void draw(SettingsPanel gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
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
		boolean click(SettingsPanel gui, double mx, double my, int x, int y, int w, int button) {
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
		void draw(SettingsPanel gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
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
		boolean click(SettingsPanel gui, double mx, double my, int x, int y, int w, int button) {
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
		int height(SettingsPanel gui, int w) {
			return ROW + Math.round(14 * this.anim);
		}

		@Override
		void draw(SettingsPanel gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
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
		boolean click(SettingsPanel gui, double mx, double my, int x, int y, int w, int button) {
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
		int height(SettingsPanel gui, int w) {
			this.layout(gui.font, 0, 0, w);
			return this.boxes.isEmpty() ? ROW : Math.round(this.boxes.getLast()[3]) + 3;
		}

		@Override
		void draw(SettingsPanel gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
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
		boolean click(SettingsPanel gui, double mx, double my, int x, int y, int w, int button) {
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
		void draw(SettingsPanel gui, GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float dt) {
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
		boolean click(SettingsPanel gui, double mx, double my, int x, int y, int w, int button) {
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

	/** The cards with the rows visible now (list settings expand into one row per entry). */
	private List<List<Row>> cards(List<List<Object>> source) {
		List<List<Row>> out = new ArrayList<>();
		for (List<Object> card : source) {
			List<Row> rs = new ArrayList<>();
			for (Object o : card) {
				if (o instanceof Setting<?> s && !s.visible()) {
					continue;
				}
				if (o instanceof ListSetting list) {
					for (ListSetting.Entry e : list.entries()) {
						rs.add(this.rowFor(e));
					}
				} else {
					rs.add(this.rowFor(o));
				}
			}
			if (!rs.isEmpty()) {
				out.add(rs);
			}
		}
		return out;
	}

	/** Height of all cards at this width (0 when none has a visible row). */
	public int contentHeight(List<List<Object>> source, int w) {
		int total = 0;
		for (List<Row> rs : this.cards(source)) {
			total += CARD_PAD * 2 + CARD_GAP;
			for (Row r : rs) {
				total += r.height(this, w);
			}
		}
		return Math.max(0, total - CARD_GAP);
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

	// ---- panel ----

	/** Draws the cards (a module's, or a HUD element's) clipped to the given box, scrolled. */
	public void draw(GuiGraphicsExtractor g, List<List<Object>> source, int x, int y, int w, int h, int mx, int my, float dt) {
		this.clipX = x;
		this.clipY = y;
		this.clipW = w;
		this.clipH = h;
		List<List<Row>> cards = this.cards(source);
		this.scroll = Math.clamp(this.scroll, 0, Math.max(0, this.contentHeight(source, w) - h));
		this.scrollAnim = Draw.approach(this.scrollAnim, this.scroll, 20, dt);
		this.placed.clear();
		g.enableScissor(x, y, x + w, y + h);
		int ry = y - Math.round(this.scrollAnim);
		for (List<Row> rs : cards) {
			int cardH = CARD_PAD * 2;
			for (Row r : rs) {
				cardH += r.height(this, w);
			}
			Draw.roundRect(g, x, ry, x + w, ry + cardH, 5, this.a(CARD));
			int yy = ry + CARD_PAD;
			for (Row r : rs) {
				int rh = r.height(this, w);
				boolean over = mx >= x && mx < x + w && my >= yy && my < yy + rh && my >= y && my < y + h;
				r.hover = Draw.approach(r.hover, over || (this.dragging != null && this.dragging.row == r) ? 1 : 0, 20, dt);
				if (r.hover > 0.01f && !(r instanceof ChipsRow)) {
					Draw.roundRect(g, x + 2, yy, x + w - 2, yy + rh, 4, this.a(Draw.alpha(0x0CFFFFFF, r.hover)));
				}
				r.draw(this, g, x, yy, w, mx, my, dt);
				this.placed.add(new Placed(r, x, yy, w, rh));
				yy += rh;
			}
			ry += cardH + CARD_GAP;
		}
		g.disableScissor();
	}

	/** True when the point is inside the box drawn last frame. */
	public boolean contains(double mx, double my) {
		return mx >= this.clipX && mx < this.clipX + this.clipW && my >= this.clipY && my < this.clipY + this.clipH;
	}

	/** Returns true if a row took the click. */
	public boolean mouseClicked(double mx, double my, int button) {
		if (!this.contains(mx, my)) {
			return false;
		}
		for (Placed p : this.placed) {
			if (mx >= p.x && mx < p.x + p.w && my >= p.y && my < p.y + p.h) {
				if (p.row.click(this, mx, my, p.x, p.y, p.w, button)) {
					this.dragging = p;
				}
				ConfigStore.save();
				return true;
			}
		}
		return false;
	}

	public boolean mouseDragged(double mx, double my) {
		if (this.dragging == null) {
			return false;
		}
		for (Placed p : this.placed) {
			if (p.row == this.dragging.row) {
				p.row.drag(mx, my, p.x, p.y, p.w);
				break;
			}
		}
		return true;
	}

	public boolean mouseReleased() {
		if (this.dragging == null) {
			return false;
		}
		this.dragging = null;
		ConfigStore.save();
		return true;
	}

	public void scroll(double sy) {
		this.scroll -= (float) sy * 18f;
	}

	public void resetScroll() {
		this.scroll = 0;
		this.scrollAnim = 0;
	}
}
