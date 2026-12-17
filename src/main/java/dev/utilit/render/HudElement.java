package dev.utilit.render;

import dev.utilit.module.Module;
import dev.utilit.setting.PositionSetting;
import dev.utilit.setting.PositionSetting.Pos;

/**
 * One movable block of the HUD. Its module calls {@link #place} each frame with the block's size and
 * draws at the returned top-left; the HUD editor reads the bounds from the last frame and moves it.
 */
public final class HudElement {
	/** Where the element goes while the user has not placed it. */
	@FunctionalInterface
	public interface Auto {
		float[] place(HudContext ctx, float w, float h);
	}

	/** Size of the element before it has ever been drawn (module off since start). */
	@FunctionalInterface
	public interface Size {
		float[] get();
	}

	public static final int GAP = 5;

	/** Stacked in the top-left column (minimap, then info, ...). */
	public static final Auto LEFT_COLUMN = (ctx, w, h) -> {
		float y = ctx.leftColumnY;
		ctx.leftColumnY = y + h + GAP;
		return new float[] {HudLayer.MARGIN, y};
	};

	private final Module owner;
	private final PositionSetting pos;
	private final Auto auto;
	private final Size hint;
	private float x, y, w, h;
	private long frame = -1;

	public HudElement(Module owner, PositionSetting pos, Auto auto, Size hint) {
		this.owner = owner;
		this.pos = pos;
		this.auto = auto;
		this.hint = hint;
	}

	/**
	 * Takes the element's place without drawing it, so the HUD editor can show and move it while its
	 * module is off (the module itself is not run).
	 */
	public void placeGhost(HudContext ctx) {
		float[] size = this.known() ? new float[] {this.w, this.h} : this.hint.get();
		this.place(ctx, size[0], size[1]);
	}

	/** Records the element's size this frame and returns where to draw its top-left corner. */
	public float[] place(HudContext ctx, float w, float h) {
		this.w = w;
		this.h = h;
		Pos p = this.pos.get();
		if (p == null) {
			float[] at = this.auto.place(ctx, w, h);
			this.x = at[0];
			this.y = at[1];
		} else {
			this.x = Math.clamp(p.ax() * (ctx.width - w) + p.dx(), 0, Math.max(0, ctx.width - w));
			this.y = Math.clamp(p.ay() * (ctx.height - h) + p.dy(), 0, Math.max(0, ctx.height - h));
		}
		this.frame = HudLayer.frame();
		return new float[] {this.x, this.y};
	}

	/** Places the element with its top-left at x, y; the anchor is the screen third its centre falls in. */
	public void moveTo(float x, float y, int screenW, int screenH) {
		x = Math.clamp(x, 0, Math.max(0, screenW - this.w));
		y = Math.clamp(y, 0, Math.max(0, screenH - this.h));
		float ax = anchor(x + this.w / 2f, screenW), ay = anchor(y + this.h / 2f, screenH);
		this.pos.set(new Pos(ax, ay, x - ax * (screenW - this.w), y - ay * (screenH - this.h)));
		this.x = x;
		this.y = y;
	}

	private static float anchor(float centre, int size) {
		return centre < size / 3f ? 0f : centre > size * 2f / 3f ? 1f : 0.5f;
	}

	/** Back to the automatic place. */
	public void reset() {
		this.pos.set(null);
	}

	public boolean custom() {
		return this.pos.get() != null;
	}

	/** True when placed on the right third, so rows inside it line up on the right edge. */
	public boolean alignRight() {
		Pos p = this.pos.get();
		return p != null && p.ax() == 1f;
	}

	/** True when the element was drawn in the latest HUD frame. */
	public boolean drawn() {
		return this.frame == HudLayer.frame();
	}

	/** True once the element has been drawn at least once, so its bounds are known. */
	public boolean known() {
		return this.frame >= 0;
	}

	public Module owner() {
		return this.owner;
	}

	public float x() {
		return this.x;
	}

	public float y() {
		return this.y;
	}

	public float w() {
		return this.w;
	}

	public float h() {
		return this.h;
	}
}
