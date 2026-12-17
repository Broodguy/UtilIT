package dev.utilit.modules;

import dev.utilit.gui.Draw;
import dev.utilit.module.Module;
import dev.utilit.render.HudContext;
import dev.utilit.render.HudElement;
import dev.utilit.render.HudLayer;
import dev.utilit.setting.NumberSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

/** Items you pick up, as a short-lived column of icon + name + count; the same item adds up. */
public final class Pickups extends Module {
	private static final int ROW_H = 13, ICON = 12;
	private final NumberSetting duration = this.add(new NumberSetting("Duration", 4f, 1f, 10f, 0.5f, "s"));
	private final NumberSetting lines = this.add(new NumberSetting("Lines", 5, 1, 10, 1));
	/** Right edge, above the hotbar; grows upward. */
	private final HudElement element = this.element(
		(ctx, w, h) -> new float[] {ctx.width - HudLayer.MARGIN - w, ctx.height - 56 - h}, () -> new float[] {90, 3 * ROW_H});
	private final List<Entry> entries = new ArrayList<>();

	private static final class Entry {
		final ItemStack icon;
		int count;
		float age, bump;

		Entry(ItemStack icon, int count) {
			this.icon = icon;
			this.count = count;
		}
	}

	public Pickups() {
		super("Pickups", true);
	}

	@Override
	protected void onDisable() {
		this.entries.clear();
	}

	/** Called by the packet hook when the local player picks up items. */
	public void picked(ItemStack stack, int amount) {
		if (stack.isEmpty() || amount <= 0) {
			return;
		}
		for (Entry e : this.entries) {
			if (ItemStack.isSameItemSameComponents(e.icon, stack)) {
				e.count += amount;
				e.age = Math.min(e.age, 0.2f);
				e.bump = 1f;
				this.entries.remove(e);
				this.entries.add(e);
				return;
			}
		}
		this.entries.add(new Entry(stack.copyWithCount(1), amount));
		while (this.entries.size() > this.lines.intValue()) {
			this.entries.removeFirst();
		}
	}

	@Override
	public void hud(HudContext ctx) {
		float life = this.duration.floatValue();
		this.entries.removeIf(e -> (e.age += ctx.dt) > life);
		if (this.entries.isEmpty()) {
			return;
		}
		float w = 0;
		for (Entry e : this.entries) {
			w = Math.max(w, ICON + 3 + Draw.pillWidth(ctx.font, name(e), "+" + e.count));
		}
		float h = this.entries.size() * ROW_H - 2;
		float[] at = this.element.place(ctx, w, h);
		boolean right = !this.element.custom() || this.element.alignRight();
		float y = at[1];
		for (Entry e : this.entries) {
			e.bump = Draw.approach(e.bump, 0, 10, ctx.dt);
			float a = Math.min(1f, Math.min(e.age / 0.15f, (life - e.age) / 0.4f));
			String label = name(e), value = "+" + e.count;
			float rw = ICON + 3 + Draw.pillWidth(ctx.font, label, value);
			float x = right ? at[0] + w - rw : at[0];
			float slide = (1f - Draw.ease(e.age / 0.15f)) * 8f * (right ? 1 : -1);
			this.icon(ctx, e.icon, x + slide, y - 0.5f, a, 1f + 0.15f * e.bump);
			Draw.pillLeft(ctx.g, ctx.font, x + ICON + 3 + slide, y + ROW_H - 2, label, value, a);
			y += ROW_H;
		}
	}

	private static String name(Entry e) {
		return e.icon.getHoverName().getString();
	}

	/** Item at icon size; items cannot fade, so a faded one is just not drawn. */
	private void icon(HudContext ctx, ItemStack st, float x, float y, float alpha, float scale) {
		if (alpha < 0.35f) {
			return;
		}
		Matrix3x2fStack pose = ctx.g.pose();
		pose.pushMatrix();
		pose.translate(x + ICON / 2f, y + ICON / 2f);
		pose.scale(ICON / 16f * scale, ICON / 16f * scale);
		ctx.g.item(st, -8, -8);
		pose.popMatrix();
	}
}
