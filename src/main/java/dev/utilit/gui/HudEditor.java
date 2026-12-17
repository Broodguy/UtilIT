package dev.utilit.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.utilit.Keys;
import dev.utilit.config.ConfigStore;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import dev.utilit.render.HudElement;
import dev.utilit.render.HudLayer;
import dev.utilit.setting.BoolSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Drag HUD elements to place them; click one to get its module's settings in a panel beside it.
 * The HUD itself keeps drawing underneath, so what is shown is exactly what is placed. Edges, the
 * screen centre and other elements snap (Shift drags freely); right-click or the reset icon puts an
 * element back in its automatic place; arrow keys nudge.
 */
public final class HudEditor extends Screen {
	private static final int PANEL_W = 236, HEAD = 24, PAD = 6, SNAP = 4, BG = 0xF2121219;

	private final @Nullable Screen parent;
	private final SettingsPanel panel = new SettingsPanel(Minecraft.getInstance().font);
	private final long openedAt = System.nanoTime();
	private long last = System.nanoTime();
	private @Nullable HudElement selected, hovered, dragging;
	private float grabX, grabY, pressX, pressY;
	private boolean moved;
	/** Snap lines of the current drag: x of vertical lines, y of horizontal lines (NaN = none). */
	private float guideX = Float.NaN, guideY = Float.NaN;
	private float panelAnim, switchAnim, resetHover;
	private int panelX, panelY, panelH;

	public HudEditor(@Nullable Screen parent) {
		super(Component.empty());
		this.parent = parent;
	}

	public static boolean open() {
		return Minecraft.getInstance().gui.screen() instanceof HudEditor;
	}

	private static List<HudElement> elements() {
		List<HudElement> out = new ArrayList<>();
		for (Module m : Modules.ALL) {
			for (HudElement e : m.elements()) {
				if (e.known()) {
					out.add(e);
				}
			}
		}
		return out;
	}

	private static boolean inside(HudElement e, double mx, double my) {
		return mx >= e.x() - 2 && mx < e.x() + e.w() + 2 && my >= e.y() - 2 && my < e.y() + e.h() + 2;
	}

	/** Topmost element under the mouse (the last one drawn wins). */
	private static @Nullable HudElement at(double mx, double my) {
		List<HudElement> all = elements();
		for (int i = all.size() - 1; i >= 0; i--) {
			if (inside(all.get(i), mx, my)) {
				return all.get(i);
			}
		}
		return null;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** No blur or dimming: the HUD under this screen is the thing being edited. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g) {}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - this.last) / 1e9f);
		this.last = now;
		float open = Draw.ease((now - this.openedAt) / 1.8e8f);
		int accent = Modules.THEME.accent();
		int mx = g.mouseX(), my = g.mouseY();
		boolean overPanel = this.selected != null && this.panelAnim > 0.5f && this.overPanel(mx, my);
		this.hovered = overPanel ? null : at(mx, my);

		// screen centre lines, faint, so placing things symmetrically is easy
		Draw.rect(g, this.width / 2f - 0.5f, 0, this.width / 2f + 0.5f, this.height, Draw.alpha(0x14FFFFFF, open));
		Draw.rect(g, 0, this.height / 2f - 0.5f, this.width, this.height / 2f + 0.5f, Draw.alpha(0x14FFFFFF, open));

		for (HudElement e : elements()) {
			float x0 = e.x() - 2, y0 = e.y() - 2, x1 = e.x() + e.w() + 2, y1 = e.y() + e.h() + 2;
			boolean off = e.ghost() || !e.drawn();
			if (off) {
				Draw.roundRect(g, x0, y0, x1, y1, 2, Draw.alpha(0xA0000000, open));
			}
			int col;
			boolean fill = false;
			if (e == this.selected) {
				col = accent;
				fill = true;
			} else if (e == this.hovered) {
				col = 0xC0FFFFFF;
			} else {
				col = off ? 0x40FFFFFF : 0x70FFFFFF;
			}
			Draw.polygon(g, new float[][] {{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}}, Draw.alpha(col, open), fill);
		}

		if (this.dragging != null && this.moved) {
			if (!Float.isNaN(this.guideX)) {
				Draw.rect(g, this.guideX - 0.5f, 0, this.guideX + 0.5f, this.height, Draw.withAlpha(accent, 0xB0));
			}
			if (!Float.isNaN(this.guideY)) {
				Draw.rect(g, 0, this.guideY - 0.5f, this.width, this.guideY + 0.5f, Draw.withAlpha(accent, 0xB0));
			}
		}

		this.panelAnim = Draw.approach(this.panelAnim, this.selected != null && !(this.dragging != null && this.moved) ? 1 : 0, 18, dt);
		if (this.selected != null && this.panelAnim > 0.01f) {
			this.drawPanel(g, this.selected, mx, my, dt);
		}
	}

	// ---- settings panel beside the selected element ----

	private void layoutPanel(HudElement e) {
		int content = this.panel.contentHeight(e.cards(), PANEL_W - PAD * 2);
		this.panelH = Math.min(HEAD + (content > 0 ? content + PAD : 0) + PAD, this.height - 16);
		float right = e.x() + e.w() + 10, left = e.x() - 10 - PANEL_W;
		boolean onRight = e.x() + e.w() / 2f < this.width / 2f;
		float px = onRight ? right : left;
		if (px < 8 || px + PANEL_W > this.width - 8) {
			px = onRight ? left : right;
		}
		this.panelX = Math.round(Math.clamp(px, 8, Math.max(8, this.width - 8 - PANEL_W)));
		this.panelY = Math.round(Math.clamp(e.y(), 8, Math.max(8, this.height - 8 - this.panelH)));
	}

	private boolean overPanel(double mx, double my) {
		return mx >= this.panelX && mx < this.panelX + PANEL_W && my >= this.panelY && my < this.panelY + this.panelH;
	}

	private void drawPanel(GuiGraphicsExtractor g, HudElement e, int mx, int my, float dt) {
		this.layoutPanel(e);
		float t = this.panelAnim;
		this.panel.alpha = t;
		int accent = Modules.THEME.accent();
		int x = this.panelX, y = this.panelY, w = PANEL_W, h = this.panelH;
		for (int i = 1; i <= 5; i++) {
			Draw.roundRect(g, x - i, y - i + 2, x + w + i, y + h + i + 2, 6 + i, this.panel.a(Draw.withAlpha(0, 14)));
		}
		Draw.roundRect(g, x, y, x + w, y + h, 6, this.panel.a(BG));

		// header: name, reset when moved, switch
		Draw.roundRect(g, x + PAD, y + 8, x + PAD + 2, y + 16, 1, this.panel.a(accent));
		this.panel.text(g, e.name(), x + PAD + 7, y + 8, SettingsPanel.TEXT);
		int sx = x + w - PAD - 26;
		boolean switchable = switchable(e);
		if (switchable) {
			this.switchAnim = Draw.approach(this.switchAnim, isOn(e) ? 1 : 0, 16, dt);
			this.panel.switchAt(g, sx + 2, y + 7, this.switchAnim);
		}
		if (e.custom()) {
			float rx = switchable ? sx - 12 : x + w - PAD - 10;
			boolean over = Math.abs(mx - rx) < 8 && Math.abs(my - (y + 12)) < 8;
			this.resetHover = Draw.approach(this.resetHover, over ? 1 : 0, 20, dt);
			Draw.resetIcon(g, rx, y + 12, 4f, this.panel.a(Draw.lerp(SettingsPanel.DIM, 0xFFFFFFFF, this.resetHover)));
		}

		if (h > HEAD + PAD) {
			this.panel.draw(g, e.cards(), x + PAD, y + HEAD, w - PAD * 2, h - HEAD - PAD, mx, my, dt);
		}
	}

	/** The header switch: the element's own when it has one, else its module's. */
	private static boolean switchable(HudElement e) {
		return e.toggle() != null || e.owner().toggleable();
	}

	private static boolean isOn(HudElement e) {
		return e.toggle() != null ? e.toggle().on() && e.owner().enabled() : e.owner().enabled();
	}

	private static void toggle(HudElement e) {
		BoolSetting t = e.toggle();
		if (t == null) {
			e.owner().toggle();
		} else if (!e.owner().enabled()) {
			// switching a piece on also switches on its module
			t.set(true);
			e.owner().setEnabled(true);
		} else {
			t.toggle();
		}
	}

	/** Returns true if the click was on the panel. */
	private boolean clickPanel(double mx, double my, int button) {
		if (this.selected == null || this.panelAnim < 0.5f || !this.overPanel(mx, my)) {
			return false;
		}
		HudElement e = this.selected;
		int sx = this.panelX + PANEL_W - PAD - 26;
		boolean switchable = switchable(e);
		if (my < this.panelY + HEAD) {
			if (switchable && mx >= sx) {
				toggle(e);
				ConfigStore.save();
			} else if (e.custom()) {
				float rx = switchable ? sx - 12 : this.panelX + PANEL_W - PAD - 10;
				if (Math.abs(mx - rx) < 8) {
					e.reset();
					ConfigStore.save();
				}
			}
			return true;
		}
		this.panel.mouseClicked(mx, my, button);
		return true;
	}

	// ---- dragging ----

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		double mx = e.x(), my = e.y();
		if (this.clickPanel(mx, my, e.button())) {
			return true;
		}
		HudElement hit = at(mx, my);
		if (hit == null) {
			this.selected = null;
			return true;
		}
		if (e.isRightMouse()) {
			hit.reset();
			ConfigStore.save();
			return true;
		}
		if (this.selected != hit) {
			this.selected = hit;
			this.panel.resetScroll();
			this.switchAnim = isOn(hit) ? 1 : 0;
		}
		this.dragging = hit;
		this.moved = false;
		this.grabX = (float) mx - hit.x();
		this.grabY = (float) my - hit.y();
		this.pressX = (float) mx;
		this.pressY = (float) my;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		HudElement d = this.dragging;
		if (d == null) {
			return this.panel.mouseDragged(e.x(), e.y()) || super.mouseDragged(e, dx, dy);
		}
		if (!this.moved && Math.abs(e.x() - this.pressX) + Math.abs(e.y() - this.pressY) < 3) {
			return true;
		}
		this.moved = true;
		float x = (float) e.x() - this.grabX, y = (float) e.y() - this.grabY;
		this.guideX = Float.NaN;
		this.guideY = Float.NaN;
		if (!e.hasShiftDown()) {
			float[] sx = this.snap(x, d.w(), true, d);
			float[] sy = this.snap(y, d.h(), false, d);
			x = sx[0];
			this.guideX = sx[1];
			y = sy[0];
			this.guideY = sy[1];
		}
		d.moveTo(Math.round(x), Math.round(y), this.width, this.height);
		return true;
	}

	/**
	 * Snaps one axis: the element's start, centre and end against the screen margin, the screen
	 * centre and the edges and centres of the other elements. Returns {position, guide line or NaN}.
	 */
	private float[] snap(float pos, float size, boolean xAxis, HudElement self) {
		int screen = xAxis ? this.width : this.height;
		List<Float> targets = new ArrayList<>(List.of((float) HudLayer.MARGIN, screen / 2f, (float) (screen - HudLayer.MARGIN)));
		for (HudElement o : elements()) {
			if (o == self) {
				continue;
			}
			float s = xAxis ? o.x() : o.y(), len = xAxis ? o.w() : o.h();
			targets.add(s);
			targets.add(s + len / 2f);
			targets.add(s + len);
			targets.add(s - HudElement.GAP);
			targets.add(s + len + HudElement.GAP);
		}
		float best = SNAP + 0.001f, out = pos, guide = Float.NaN;
		float[] offsets = {0, size / 2f, size};
		for (float t : targets) {
			for (float off : offsets) {
				float dist = Math.abs(pos + off - t);
				if (dist < best) {
					best = dist;
					out = t - off;
					guide = t;
				}
			}
		}
		return new float[] {out, guide};
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (this.dragging != null) {
			this.dragging = null;
			if (this.moved) {
				ConfigStore.save();
			}
			this.moved = false;
			return true;
		}
		this.panel.mouseReleased();
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		if (this.selected != null && this.overPanel(mx, my)) {
			this.panel.scroll(sy);
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (Keys.menu.matches(e) || Keys.hud.matches(e)) {
			this.onClose();
			return true;
		}
		HudElement s = this.selected;
		if (s != null) {
			int step = e.hasShiftDown() ? 10 : 1;
			int dx = 0, dy = 0;
			switch (e.key()) {
				case InputConstants.KEY_LEFT -> dx = -step;
				case InputConstants.KEY_RIGHT -> dx = step;
				case InputConstants.KEY_UP -> dy = -step;
				case InputConstants.KEY_DOWN -> dy = step;
				case InputConstants.KEY_DELETE, InputConstants.KEY_BACKSPACE -> {
					s.reset();
					ConfigStore.save();
					return true;
				}
				default -> {}
			}
			if (dx != 0 || dy != 0) {
				s.moveTo(s.x() + dx, s.y() + dy, this.width, this.height);
				ConfigStore.save();
				return true;
			}
		}
		return super.keyPressed(e);
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(this.parent instanceof ClickGui ? new ClickGui() : null);
	}

	@Override
	public void removed() {
		ConfigStore.save();
	}
}
