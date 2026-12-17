package dev.utilit.gui;

import dev.utilit.Keys;
import dev.utilit.module.Modules;
import dev.utilit.modules.Waypoint;
import dev.utilit.modules.Waypoints;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Waypoint manager: the list on the left (filter by dimension, per-point world and map toggles,
 * a master toggle and add-here), the selected point's editor on the right.
 */
public final class WaypointScreen extends Screen {
	private static final int ROW = 20;
	private int W = 420, H = 236, LIST_W = 236;
	private static final int BG = 0xF2121219, FIELD = 0xFF1B1B24, TEXT = 0xFFE9E9F2, DIM = 0xFF8B8B9C, TRACK = 0xFF2A2A36, RED = 0xFFFF4D5E;
	private static final String[] DIMS = {"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end", ""};
	private static final String[] DIM_NAMES = {"Overworld", "Nether", "End", "All"};

	private final Waypoints wps = Modules.WAYPOINTS;
	private final long openedAt = System.nanoTime();
	private long last = System.nanoTime();
	private @Nullable Waypoint selected;
	private int filter = -1;
	private float scroll;
	private float scrollAnim;
	private float filterAnim = -1;
	private float selAnim = -1;
	private float alpha = 1f;
	private float dimAnim = -1;
	private List<Waypoint> visibleRows = new ArrayList<>();

	private EditBox name;
	private EditBox bx;
	private EditBox by;
	private EditBox bz;

	public WaypointScreen() {
		super(Component.empty());
	}

	public WaypointScreen(Waypoint select) {
		this();
		this.selected = select;
	}

	private int left() {
		return (this.width - W) / 2;
	}

	private int top() {
		return (this.height - H) / 2;
	}

	private int editX() {
		return this.left() + LIST_W + 17;
	}

	private int editW() {
		return W - LIST_W - 25;
	}

	@Override
	protected void init() {
		this.W = Math.min(420, this.width - 16);
		this.H = Math.min(236, this.height - 16);
		this.LIST_W = Math.round(this.W * 0.56f);
		LocalPlayer p = this.minecraft.player;
		if (this.filter < 0) {
			this.filter = 3;
			if (p != null) {
				String here = Waypoints.currentDim(p);
				for (int i = 0; i < 3; i++) {
					if (DIMS[i].equals(here)) {
						this.filter = i;
					}
				}
			}
			this.filterAnim = this.filter;
		}
		int ex = this.editX(), ew = this.editW(), ey = this.top() + 8;
		this.name = this.field(ex + 5, ey + 4, ew - 10, 32);
		this.name.setResponder(s -> {
			if (this.selected != null && !s.equals(this.selected.name)) {
				this.selected.name = s;
				this.wps.save();
			}
		});
		int cw = (ew - 8) / 3;
		this.bx = this.number(ex, ey + 24, cw, v -> this.selected.x = v);
		this.by = this.number(ex + cw + 4, ey + 24, cw, v -> this.selected.y = v);
		this.bz = this.number(ex + 2 * (cw + 4), ey + 24, cw, v -> this.selected.z = v);
		this.load();
	}

	private EditBox field(int x, int y, int w, int max) {
		EditBox b = new EditBox(this.font, x, y, w, 10, Component.empty());
		b.setBordered(false);
		b.setTextColor(TEXT);
		b.setTextShadow(false);
		b.setMaxLength(max);
		return this.addRenderableWidget(b);
	}

	private EditBox number(int x, int y, int w, IntConsumer set) {
		EditBox b = this.field(x + 14, y + 4, w - 18, 9);
		b.setResponder(s -> {
			if (this.selected == null) {
				return;
			}
			try {
				set.accept(Integer.parseInt(s.trim()));
				b.setTextColor(TEXT);
				this.wps.save();
			} catch (NumberFormatException e) {
				b.setTextColor(RED);
			}
		});
		return b;
	}

	/** Puts the selected point's values into the fields. */
	private void load() {
		Waypoint w = this.selected;
		for (EditBox b : new EditBox[] {this.name, this.bx, this.by, this.bz}) {
			b.setVisible(w != null);
			b.setFocused(false);
		}
		if (w == null) {
			return;
		}
		this.name.setValue(w.name);
		this.bx.setValue(String.valueOf(w.x));
		this.by.setValue(String.valueOf(w.y));
		this.bz.setValue(String.valueOf(w.z));
		for (EditBox b : new EditBox[] {this.bx, this.by, this.bz}) {
			b.setTextColor(TEXT);
		}
	}

	private void select(@Nullable Waypoint w) {
		this.selected = w;
		this.setFocused(null);
		this.load();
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

	private int a(int c) {
		return Draw.alpha(c, this.alpha);
	}

	private void text(GuiGraphicsExtractor g, String s, float x, float y, int color) {
		g.text(this.font, s, Math.round(x), Math.round(y), this.a(color), false);
	}

	private List<Waypoint> rows() {
		LocalPlayer p = this.minecraft.player;
		List<Waypoint> out = new ArrayList<>();
		for (Waypoint w : this.wps.points()) {
			if (this.filter == 3 || w.dimension.equals(DIMS[this.filter])) {
				out.add(w);
			}
		}
		if (p != null) {
			out.sort(Comparator.comparingDouble(w -> this.distance(p, w)));
		}
		return out;
	}

	/** Distance in blocks, or infinity when the point is in an unrelated dimension. */
	private double distance(LocalPlayer p, Waypoint w) {
		String here = Waypoints.currentDim(p);
		double scale;
		if (w.dimension.equals(here)) {
			scale = 1;
		} else if (w.dimension.equals(DIMS[0]) && here.equals(DIMS[1])) {
			scale = 1 / 8.0;
		} else if (w.dimension.equals(DIMS[1]) && here.equals(DIMS[0])) {
			scale = 8;
		} else {
			return Double.POSITIVE_INFINITY;
		}
		double dx = (w.x + 0.5) * scale - p.getX(), dy = w.y - p.getY(), dz = (w.z + 0.5) * scale - p.getZ();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	// ---- layout of the list column ----

	/** Left edge of each filter segment, and the right edge of the last one. */
	private float[] segs(float x) {
		float[] out = new float[DIM_NAMES.length + 1];
		out[0] = x;
		for (int i = 0; i < DIM_NAMES.length; i++) {
			out[i + 1] = out[i] + this.font.width(DIM_NAMES[i]) + 10;
		}
		return out;
	}

	/** Editor dimension segments: each label plus an equal share of the spare width. */
	private float[] dimSegs(float x, float w) {
		float text = 0;
		for (int i = 0; i < 3; i++) {
			text += this.font.width(DIM_NAMES[i]);
		}
		float pad = (w - text) / 3f;
		float[] out = new float[4];
		out[0] = x;
		for (int i = 0; i < 3; i++) {
			out[i + 1] = out[i] + this.font.width(DIM_NAMES[i]) + pad;
		}
		return out;
	}

	private int listTop() {
		return this.top() + 30;
	}

	private int listBottom() {
		return this.top() + H - 8;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - this.last) / 1e9f);
		this.last = now;
		this.alpha = Draw.ease((now - this.openedAt) / 1.2e8f);
		int accent = Modules.THEME.accent();
		int x = this.left(), y = this.top();
		int mx = g.mouseX(), my = g.mouseY();
		LocalPlayer p = this.minecraft.player;

		for (int i = 1; i <= 6; i++) {
			Draw.roundRect(g, x - i, y - i + 2, x + W + i, y + H + i + 2, 6 + i, this.a(Draw.withAlpha(0, 14)));
		}
		Draw.roundRect(g, x, y, x + W, y + H, 6, this.a(BG));
		Draw.rect(g, x + LIST_W + 12, y + 8, x + LIST_W + 13, y + H - 8, this.a(0x14FFFFFF));

		// toolbar: dimension filter, master toggle, add
		int lx = x + 8, ty = y + 8;
		float[] seg = this.segs(lx);
		this.filterAnim = this.filterAnim < 0 ? this.filter : Draw.approach(this.filterAnim, this.filter, 20, dt);
		int fi = Math.min(3, (int) this.filterAnim);
		float ft = this.filterAnim - fi;
		float hl = seg[fi] + (seg[Math.min(4, fi + 1)] - seg[fi]) * ft;
		float hr = seg[fi + 1] + (seg[Math.min(4, fi + 2)] - seg[fi + 1]) * ft;
		Draw.roundRect(g, lx, ty, seg[4], ty + 16, 4, this.a(TRACK));
		Draw.roundRect(g, hl + 1, ty + 1, hr - 1, ty + 15, 3, this.a(accent));
		for (int i = 0; i < 4; i++) {
			float t = 1f - Math.min(1f, Math.abs(this.filterAnim - i));
			this.text(g, DIM_NAMES[i], seg[i] + 5, ty + 4, Draw.lerp(DIM, 0xFFFFFFFF, t));
		}
		float addX = x + LIST_W + 4 - 16, eyeX = addX - 20;
		boolean vis = this.wps.visible();
		this.button(g, eyeX, ty, mx, my, vis ? accent : TRACK);
		Icons.eye(g, eyeX + 8, ty + 8, this.a(vis ? 0xFFFFFFFF : DIM), !vis);
		this.button(g, addX, ty, mx, my, TRACK);
		Icons.plus(g, addX + 8, ty + 8, this.a(0xFFFFFFFF));

		// list
		this.visibleRows = this.rows();
		int top = this.listTop(), bottom = this.listBottom();
		float total = this.visibleRows.size() * ROW;
		this.scroll = Math.clamp(this.scroll, 0, Math.max(0, total - (bottom - top)));
		this.scrollAnim = Draw.approach(this.scrollAnim, this.scroll, 20, dt);
		g.enableScissor(lx, top, lx + LIST_W, bottom);
		int selIdx = this.selected == null ? -1 : this.visibleRows.indexOf(this.selected);
		if (selIdx >= 0) {
			this.selAnim = this.selAnim < 0 ? selIdx : Draw.approach(this.selAnim, selIdx, 22, dt);
			float sy = top + this.selAnim * ROW - this.scrollAnim;
			Draw.roundRect(g, lx, sy, lx + LIST_W, sy + ROW, 4, this.a(0x16FFFFFF));
			Draw.roundRect(g, lx, sy + 5, lx + 2, sy + ROW - 5, 1, this.a(accent));
		} else {
			this.selAnim = -1;
		}
		for (int i = 0; i < this.visibleRows.size(); i++) {
			Waypoint w = this.visibleRows.get(i);
			float ry = top + i * ROW - this.scrollAnim;
			if (ry + ROW < top || ry > bottom) {
				continue;
			}
			boolean over = mx >= lx && mx < lx + LIST_W && my >= ry && my < ry + ROW && my >= top && my < bottom;
			if (over && i != selIdx) {
				Draw.roundRect(g, lx, ry, lx + LIST_W, ry + ROW, 4, this.a(0x0CFFFFFF));
			}
			boolean any = w.shown || w.map;
			float fade = any && vis ? 1f : 0.4f;
			Draw.badge(g, this.font, lx + 11, ry + 10, Draw.initial(w.name), w.color, this.alpha * fade);
			int right = lx + LIST_W;
			float mapX = right - 13, eyeIx = right - 31;
			Icons.eye(g, eyeIx, ry + 10, this.a(w.shown ? 0xFFFFFFFF : Draw.alpha(DIM, 0.6f)), !w.shown);
			Icons.map(g, mapX, ry + 10, this.a(w.map ? 0xFFFFFFFF : Draw.alpha(DIM, 0.6f)), !w.map);
			String value;
			double dist = p == null ? Double.POSITIVE_INFINITY : this.distance(p, w);
			if (Double.isInfinite(dist)) {
				value = Waypoints.dimName(w.dimension);
			} else {
				value = dist >= 10000 ? String.format("%.1fk", dist / 1000) : Math.round(dist) + "m";
			}
			int vx = Math.round(eyeIx - 11 - this.font.width(value));
			this.text(g, value, vx, ry + 6, DIM);
			String label = this.font.plainSubstrByWidth(w.name, vx - (lx + 22) - 6);
			this.text(g, label, lx + 22, ry + 6, Draw.lerp(DIM, TEXT, Math.max(fade, i == selIdx ? 1 : 0)));
		}
		g.disableScissor();

		// editor
		if (this.selected != null) {
			this.editor(g, mx, my, accent, dt);
		}

		super.extractRenderState(g);
	}

	private void button(GuiGraphicsExtractor g, float x, float y, int mx, int my, int color) {
		boolean over = mx >= x && mx < x + 16 && my >= y && my < y + 16;
		Draw.roundRect(g, x, y, x + 16, y + 16, 4, this.a(over ? Draw.lerp(color, 0xFFFFFFFF, 0.12f) : color));
	}

	private void editor(GuiGraphicsExtractor g, int mx, int my, int accent, float dt) {
		Waypoint w = this.selected;
		int ex = this.editX(), ew = this.editW(), ey = this.top() + 8;
		this.fieldBg(g, ex, ey, ew, 18, this.name.isFocused(), accent);
		int cw = (ew - 8) / 3;
		String[] axes = {"X", "Y", "Z"};
		EditBox[] boxes = {this.bx, this.by, this.bz};
		for (int i = 0; i < 3; i++) {
			int fx = ex + i * (cw + 4);
			this.fieldBg(g, fx, ey + 22, cw, 16, boxes[i].isFocused(), accent);
			this.text(g, axes[i], fx + 5, ey + 27, DIM);
		}

		// dimension
		int dy = ey + 44;
		float[] seg = this.dimSegs(ex, ew);
		int di = 0;
		for (int i = 0; i < 3; i++) {
			if (DIMS[i].equals(w.dimension)) {
				di = i;
			}
		}
		boolean known = w.dimension.equals(DIMS[di]);
		this.dimAnim = this.dimAnim < 0 ? di : Draw.approach(this.dimAnim, di, 20, dt);
		Draw.roundRect(g, ex, dy, ex + ew, dy + 16, 4, this.a(TRACK));
		if (known) {
			int fi = Math.min(2, (int) this.dimAnim);
			float ft = this.dimAnim - fi;
			float hl = seg[fi] + (seg[Math.min(3, fi + 1)] - seg[fi]) * ft;
			float hr = seg[fi + 1] + (seg[Math.min(3, fi + 2)] - seg[fi + 1]) * ft;
			Draw.roundRect(g, hl + 1, dy + 1, hr - 1, dy + 15, 3, this.a(accent));
		}
		for (int i = 0; i < 3; i++) {
			float t = known ? 1f - Math.min(1f, Math.abs(this.dimAnim - i)) : 0f;
			this.text(g, DIM_NAMES[i], (seg[i] + seg[i + 1] - this.font.width(DIM_NAMES[i])) / 2f, dy + 4, Draw.lerp(DIM, 0xFFFFFFFF, t));
		}

		// colour
		int cy = ey + 66;
		float cell = ew / 6f;
		for (int i = 0; i < Waypoints.PALETTE.length; i++) {
			float sx = ex + (i % 6) * cell, sy = cy + (i / 6) * 16;
			int col = Waypoints.PALETTE[i];
			boolean on = (w.color | 0xFF000000) == col;
			boolean over = mx >= sx && mx < sx + cell && my >= sy && my < sy + 16;
			if (on) {
				Draw.roundRect(g, sx + 1, sy, sx + cell - 1, sy + 14, 4, this.a(0xFFFFFFFF));
			}
			Draw.roundRect(g, sx + 2.5f, sy + 1.5f, sx + cell - 2.5f, sy + 12.5f, 3, this.a(0xFF000000));
			Draw.roundRect(g, sx + 3, sy + 2, sx + cell - 3, sy + 12, 2.5f, this.a(over && !on ? Draw.lerp(col, 0xFFFFFFFF, 0.25f) : col));
		}

		// world / map
		int ty = ey + 104;
		this.toggleChip(g, ex, ty, (ew - 4) / 2f, w.shown, true, mx, my, accent);
		this.toggleChip(g, ex + (ew - 4) / 2f + 4, ty, (ew - 4) / 2f, w.map, false, mx, my, accent);

		// move here, delete
		int by = this.top() + H - 24;
		this.button(g, ex, by, mx, my, TRACK);
		Icons.target(g, ex + 8, by + 8, this.a(0xFFFFFFFF));
		boolean overDel = mx >= ex + ew - 16 && mx < ex + ew && my >= by && my < by + 16;
		Draw.roundRect(g, ex + ew - 16, by, ex + ew, by + 16, 4, this.a(overDel ? RED : TRACK));
		Icons.cross(g, ex + ew - 8, by + 8, this.a(overDel ? 0xFFFFFFFF : RED));

		if (this.minecraft.player != null) {
			double d = this.distance(this.minecraft.player, w);
			if (!Double.isInfinite(d)) {
				String s = Math.round(d) + "m";
				this.text(g, s, ex + ew / 2f - this.font.width(s) / 2f, by + 4, DIM);
			}
		}
	}

	private void toggleChip(GuiGraphicsExtractor g, float x, float y, float w, boolean on, boolean world, int mx, int my, int accent) {
		boolean over = mx >= x && mx < x + w && my >= y && my < y + 18;
		Draw.roundRect(g, x, y, x + w, y + 18, 4, this.a(on ? Draw.withAlpha(accent, over ? 0x48 : 0x30) : over ? 0x1CFFFFFF : 0x10FFFFFF));
		int ic = on ? 0xFFFFFFFF : DIM;
		if (world) {
			Icons.eye(g, x + w / 2f, y + 9, this.a(ic), !on);
		} else {
			Icons.map(g, x + w / 2f, y + 9, this.a(ic), !on);
		}
	}

	private void fieldBg(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean focused, int accent) {
		if (focused) {
			Draw.roundRect(g, x - 1, y - 1, x + w + 1, y + h + 1, 5, this.a(accent));
		}
		Draw.roundRect(g, x, y, x + w, y + h, 4, this.a(FIELD));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		double mx = e.x(), my = e.y();
		int x = this.left(), y = this.top();
		int lx = x + 8, ty = y + 8;
		float[] seg = this.segs(lx);
		if (my >= ty && my < ty + 16) {
			for (int i = 0; i < 4; i++) {
				if (mx >= seg[i] && mx < seg[i + 1]) {
					this.filter = i;
					this.scroll = 0;
					return true;
				}
			}
			float addX = x + LIST_W + 4 - 16, eyeX = addX - 20;
			if (mx >= eyeX && mx < eyeX + 16) {
				this.wps.toggleVisible();
				return true;
			}
			if (mx >= addX && mx < addX + 16 && this.minecraft.player != null) {
				Waypoint w = this.wps.addHere(this.minecraft.player);
				String d = w.dimension;
				for (int i = 0; i < 3; i++) {
					if (DIMS[i].equals(d) && this.filter != 3) {
						this.filter = i;
					}
				}
				this.select(w);
				this.setFocused(this.name);
				this.name.setFocused(true);
				return true;
			}
		}
		int top = this.listTop(), bottom = this.listBottom();
		if (mx >= lx && mx < lx + LIST_W && my >= top && my < bottom) {
			int i = (int) ((my - top + this.scrollAnim) / ROW);
			if (i >= 0 && i < this.visibleRows.size()) {
				Waypoint w = this.visibleRows.get(i);
				int right = lx + LIST_W;
				if (mx >= right - 22) {
					w.map = !w.map;
					this.wps.save();
				} else if (mx >= right - 40) {
					w.shown = !w.shown;
					this.wps.save();
				} else {
					this.select(this.selected == w ? null : w);
				}
			} else {
				this.select(null);
			}
			return true;
		}
		if (this.selected != null && this.editorClick(mx, my)) {
			return true;
		}
		return super.mouseClicked(e, doubleClick);
	}

	private boolean editorClick(double mx, double my) {
		Waypoint w = this.selected;
		int ex = this.editX(), ew = this.editW(), ey = this.top() + 8;
		int dy = ey + 44;
		if (mx >= ex && mx < ex + ew && my >= dy && my < dy + 16) {
			float[] seg = this.dimSegs(ex, ew);
			for (int i = 0; i < 3; i++) {
				if (mx >= seg[i] && mx < seg[i + 1]) {
					w.dimension = DIMS[i];
				}
			}
			this.wps.save();
			return true;
		}
		int cy = ey + 66;
		float cell = ew / 6f;
		if (mx >= ex && mx < ex + ew && my >= cy && my < cy + 32) {
			int i = (int) ((mx - ex) / cell) + 6 * (int) ((my - cy) / 16);
			if (i >= 0 && i < Waypoints.PALETTE.length) {
				w.color = Waypoints.PALETTE[i];
				this.wps.save();
			}
			return true;
		}
		int ty = ey + 104;
		if (my >= ty && my < ty + 18 && mx >= ex && mx < ex + ew) {
			if (mx < ex + ew / 2f) {
				w.shown = !w.shown;
			} else {
				w.map = !w.map;
			}
			this.wps.save();
			return true;
		}
		int by = this.top() + H - 24;
		if (my >= by && my < by + 16) {
			if (mx >= ex && mx < ex + 16 && this.minecraft.player != null) {
				LocalPlayer p = this.minecraft.player;
				w.x = p.getBlockX();
				w.y = p.getBlockY();
				w.z = p.getBlockZ();
				w.dimension = Waypoints.currentDim(p);
				this.wps.save();
				this.load();
				return true;
			}
			if (mx >= ex + ew - 16 && mx < ex + ew) {
				this.wps.remove(w);
				this.select(null);
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		this.scroll -= (float) sy * 18f;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		boolean typing = this.getFocused() instanceof EditBox box && box.isFocused();
		if (typing) {
			if (e.key() == 257 || e.key() == 335) {
				this.setFocused(null);
				this.load();
				return true;
			}
			return super.keyPressed(e);
		}
		if (Keys.waypoints.matches(e)) {
			this.onClose();
			return true;
		}
		if (e.key() == 261 && this.selected != null) {
			this.wps.remove(this.selected);
			this.select(null);
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void removed() {
		this.wps.save();
	}
}
