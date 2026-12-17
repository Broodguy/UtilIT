package dev.utilit.gui;

import dev.utilit.Keys;
import dev.utilit.config.ConfigStore;
import dev.utilit.module.Module;
import dev.utilit.module.Modules;
import dev.utilit.setting.Setting;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

/**
 * The module menu: modules with their switches on the left, the selected module's settings on the
 * right ({@link SettingsPanel}), and the HUD editor button at the bottom of the sidebar.
 */
public final class ClickGui extends Screen {
	private static final int TAB = 24, CONTENT = 256, MIN_H = 214;
	private static final int BG = 0xF2121219, SIDEBG = 0xF20C0C11, TEXT = SettingsPanel.TEXT, DIM = SettingsPanel.DIM;

	private static int selected;
	private final List<Module> modules = Modules.ALL;
	private final SettingsPanel panel = new SettingsPanel(Minecraft.getInstance().font);
	private final long openedAt = System.nanoTime();
	private final float[] switchAnim;
	private long last = System.nanoTime();
	private float tabAnim = selected;
	private float hudHover;
	private int side = 92, width_ = 340, height_ = MIN_H;

	public ClickGui() {
		super(Component.empty());
		this.switchAnim = new float[this.modules.size()];
		for (int i = 0; i < this.modules.size(); i++) {
			this.switchAnim[i] = this.modules.get(i).enabled() ? 1 : 0;
		}
	}

	private void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
		this.panel.text(g, s, x, y, color);
	}

	private int a(int color) {
		return this.panel.a(color);
	}

	private int left() {
		return (this.width - this.width_) / 2;
	}

	private int top() {
		return (this.height - this.height_) / 2;
	}

	private int hudButtonY() {
		return this.top() + this.height_ - 8 - 22;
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
		// one extra tab-height at the bottom of the sidebar for the HUD editor button
		this.height_ = Math.max(MIN_H, 16 + (this.modules.size() + 1) * TAB);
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
		this.panel.alpha = open;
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
				this.panel.switchAt(g, x + this.side - 34, ty + 6, on);
			}
			int col = Draw.lerp(DIM, TEXT, Math.max(d, on * 0.8f));
			this.text(g, m.name(), x + 14, ty + 7, on > 0.5f ? Draw.lerp(col, accent, 0.35f) : col);
		}

		// HUD editor button
		int by = this.hudButtonY();
		boolean overHud = mx >= x + 6 && mx < x + this.side - 6 && my >= by && my < by + 22;
		this.hudHover = Draw.approach(this.hudHover, overHud ? 1 : 0, 20, dt);
		Draw.roundRect(g, x + 6, by, x + this.side - 6, by + 22, 4, this.a(Draw.alpha(0x16FFFFFF, this.hudHover)));
		Draw.layoutIcon(g, x + this.side / 2f, by + 11, this.a(Draw.lerp(DIM, accent, this.hudHover)));

		// settings, in cards
		this.panel.draw(g, this.modules.get(selected).cards(), this.contentX(), y + 8, this.contentW(), h - 16, mx, my, dt);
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
					this.panel.resetScroll();
				}
				return true;
			}
		}
		int by = this.hudButtonY();
		if (mx >= x + 6 && mx < x + this.side - 6 && my >= by && my < by + 22) {
			Minecraft.getInstance().gui.setScreen(new HudEditor(this));
			return true;
		}
		if (this.panel.mouseClicked(mx, my, e.button())) {
			return true;
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		return this.panel.mouseDragged(e.x(), e.y()) || super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		this.panel.mouseReleased();
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		this.panel.scroll(sy);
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
