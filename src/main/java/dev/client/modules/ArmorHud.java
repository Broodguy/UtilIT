package dev.client.modules;

import dev.client.gui.Draw;
import dev.client.module.Module;
import dev.client.render.HudContext;
import dev.client.render.HudLayer;
import dev.client.setting.BoolSetting;
import dev.client.setting.ChoiceSetting;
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
	private final ChoiceSetting position;
	private float time;

	public ArmorHud() {
		super("Armor", true);
		this.chips(new Chip(this.armor, 0), new Chip(this.mainHand, 0), new Chip(this.offHand, 0), new Chip(this.warn, 0xFFFF4D5E));
		this.card();
		this.position = this.add(new ChoiceSetting("Position", "Hotbar", "Hotbar", "Left"));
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
			return;
		}
		float x, y;
		if (this.position.is("Left")) {
			x = HudLayer.MARGIN;
			y = ctx.leftColumnY;
			ctx.leftColumnY += 24;
		} else {
			boolean offhandRight = p.getMainArm() == HumanoidArm.LEFT && !p.getOffhandItem().isEmpty();
			x = ctx.width / 2f + 91 + 8 + (offhandRight ? 29 : 0);
			y = ctx.height - 21;
		}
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
