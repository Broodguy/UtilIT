package dev.utilit.modules;

import dev.utilit.gui.Draw;
import dev.utilit.gui.HudEditor;
import dev.utilit.module.Module;
import dev.utilit.render.HudContext;
import dev.utilit.render.HudElement;
import dev.utilit.setting.BoolSetting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** Worn armour and held tools with durability bars; low items pulse. */
public final class ArmorHud extends Module {
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final float LOW = 0.1f;
	private final BoolSetting armor = this.chip("Armor", true);
	private final BoolSetting mainHand = this.chip("Main hand", true);
	private final BoolSetting offHand = this.chip("Off hand", true);
	private final BoolSetting warn = this.chip("Warn when low", true);
	/** Right of the hotbar, past the off-hand slot when that is on the right. */
	private final HudElement element = this.element((ctx, w, h) -> {
		LocalPlayer p = ctx.mc.player;
		boolean offhandRight = p.getMainArm() == HumanoidArm.LEFT && !p.getOffhandItem().isEmpty();
		return new float[] {ctx.width / 2f + 91 + 7 + (offhandRight ? 29 : 0), ctx.height - 22};
	}, () -> new float[] {4 * 19, 21});
	private float time;

	public ArmorHud() {
		super("Armor", true);
		this.chips(new Chip(this.armor, 0), new Chip(this.mainHand, 0), new Chip(this.offHand, 0), new Chip(this.warn, 0xFFFF4D5E));
	}

	@Override
	public void hud(HudContext ctx) {
		LocalPlayer p = ctx.mc.player;
		this.time += ctx.dt;
		List<ItemStack> items = new ArrayList<>();
		if (this.armor.on()) {
			for (EquipmentSlot s : ARMOR) {
				ItemStack st = p.getItemBySlot(s);
				if (!st.isEmpty()) {
					items.add(st);
				}
			}
		}
		if (this.mainHand.on() && p.getMainHandItem().isDamageableItem()) {
			items.add(p.getMainHandItem());
		}
		if (this.offHand.on() && p.getOffhandItem().isDamageableItem()) {
			items.add(p.getOffhandItem());
		}
		if (items.isEmpty()) {
			if (!HudEditor.open()) {
				return;
			}
			// nothing worn: empty frames so the element can still be placed
			float[] at = this.element.place(ctx, 4 * 19, 21);
			for (int i = 0; i < 4; i++) {
				Draw.outline(ctx.g, at[0] + i * 19 + 1, at[1] + 1, at[0] + i * 19 + 18, at[1] + 18, 1f, 0x50FFFFFF);
			}
			return;
		}
		float[] at = this.element.place(ctx, items.size() * 19, 21);
		float x = at[0] + 1, y = at[1] + 1;
		for (ItemStack st : items) {
			this.slot(ctx, st, x, y);
			x += 19;
		}
	}

	private void slot(HudContext ctx, ItemStack st, float x, float y) {
		boolean damageable = st.isDamageableItem() && st.getMaxDamage() > 0;
		float frac = damageable ? 1f - st.getDamageValue() / (float) st.getMaxDamage() : 1f;
		if (damageable && this.warn.on() && frac < LOW) {
			float pulse = 0.45f + 0.55f * (0.5f + 0.5f * (float) Math.sin(this.time * 7f));
			int c = Draw.alpha(0xFFFF4D5E, pulse);
			Draw.polygon(ctx.g, new float[][] {{x - 1, y - 1}, {x + 17, y - 1}, {x + 17, y + 17}, {x - 1, y + 17}}, c, true);
		}
		ctx.g.item(st, Math.round(x), Math.round(y));
		if (damageable) {
			Draw.bar(ctx.g, x + 1, y + 18, 14, 1.5f, frac, Draw.healthColor(frac), 1f);
		}
	}
}
