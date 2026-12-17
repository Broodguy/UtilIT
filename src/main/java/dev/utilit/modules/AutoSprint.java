package dev.utilit.modules;

import dev.utilit.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Sprints whenever you walk forward and vanilla would let you sprint. */
public final class AutoSprint extends Module {
	public AutoSprint() {
		super("Auto Sprint", false);
	}

	@Override
	public void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.gui.screen() != null) {
			return;
		}
		boolean canSprint = mc.options.keyUp.isDown() && !p.isShiftKeyDown() && !p.isUsingItem()
			&& !p.horizontalCollision && (p.getFoodData().getFoodLevel() > 6 || p.getAbilities().mayfly);
		if (canSprint && !p.isSprinting()) {
			p.setSprinting(true);
		}
	}
}
