package dev.utilit.gui;

import dev.utilit.render.HudContext;
import org.jspecify.annotations.Nullable;

/** A short pill under the crosshair confirming an action (waypoint added, tool kept, ...). */
public final class Toast {
	private static final float LIFE = 1.6f;
	private static @Nullable String label;
	private static String value = "";
	private static int color;
	private static float time;

	private Toast() {}

	public static void show(String label, String value, int color) {
		Toast.label = label;
		Toast.value = value;
		Toast.color = color;
		time = LIFE;
	}

	public static void draw(HudContext ctx) {
		if (label == null) {
			return;
		}
		time -= ctx.dt;
		if (time <= 0) {
			label = null;
			return;
		}
		float a = Math.min(1f, time / 0.3f) * Math.min(1f, (LIFE - time) / 0.15f + 0.01f);
		float cx = ctx.width / 2f + 4;
		float bottom = ctx.height / 2f - 18;
		Draw.pill(ctx.g, ctx.font, cx, bottom, label, value, a);
		float left = cx - (Draw.pillWidth(ctx.font, label, value) - 6) / 2f - 3;
		Draw.circle(ctx.g, left - 5, bottom - ctx.font.lineHeight / 2f - 1, 2.2f, Draw.alpha(Draw.SHADOW, a));
		Draw.circle(ctx.g, left - 5, bottom - ctx.font.lineHeight / 2f - 1, 1.6f, Draw.alpha(color, a));
	}
}
