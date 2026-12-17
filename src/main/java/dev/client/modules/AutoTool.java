package dev.client.modules;

import dev.client.gui.Toast;
import dev.client.module.Module;
import dev.client.setting.BoolSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Picks the fastest hotbar tool when you start breaking a block, and switches back afterwards. */
public final class AutoTool extends Module {
	/** Tools with this many uses left or fewer are not picked when Spare tools is on. */
	private static final int SPARE_USES = 5;
	private final BoolSetting back = this.chip("Switch back", true);
	private final BoolSetting spare = this.chip("Spare tools", true);
	private final BoolSetting sneak = this.chip("Off while sneaking", true);

	private int previous = -1;
	private int switchedTo = -1;
	private int idle;

	public AutoTool() {
		super("Auto Tool", false);
		this.chips(new Chip(this.back, 0), new Chip(this.spare, 0xFFFF4D5E), new Chip(this.sneak, 0));
	}

	/** Called right before the game starts breaking a block. */
	public void beforeBreak(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (!this.enabled() || p == null || mc.level == null || p.isCreative() || (this.sneak.on() && p.isShiftKeyDown())) {
			return;
		}
		BlockState state = mc.level.getBlockState(pos);
		if (state.isAir()) {
			return;
		}
		Inventory inv = p.getInventory();
		int current = inv.getSelectedSlot();
		int best = current;
		float bestScore = this.score(inv.getItem(current), state);
		for (int i = 0; i < 9; i++) {
			float s = this.score(inv.getItem(i), state);
			if (s > bestScore + 1e-4f) {
				best = i;
				bestScore = s;
			}
		}
		if (best != current) {
			if (this.spare.on() && this.score(inv.getItem(current), state) < 0) {
				Toast.show(inv.getItem(current).getHoverName().getString(), "", 0xFFFF4D5E);
			}
			if (this.previous < 0) {
				this.previous = current;
			}
			inv.setSelectedSlot(best);
			this.switchedTo = best;
		}
		this.idle = 0;
	}

	private float score(ItemStack stack, BlockState state) {
		if (this.spare.on() && stack.isDamageableItem() && stack.getMaxDamage() - stack.getDamageValue() <= SPARE_USES) {
			return -1f;
		}
		float speed = stack.getDestroySpeed(state);
		if (state.requiresCorrectToolForDrops() && !stack.isCorrectToolForDrops(state)) {
			speed *= 0.25f;
		}
		// for blocks no tool speeds up, prefer an item that won't lose durability
		if (speed <= 1f && stack.isDamageableItem()) {
			speed -= 0.01f;
		}
		return speed;
	}

	@Override
	public void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (this.previous < 0 || p == null) {
			return;
		}
		Inventory inv = p.getInventory();
		if (inv.getSelectedSlot() != this.switchedTo) {
			// the player changed slot themselves
			this.previous = -1;
			return;
		}
		if (mc.options.keyAttack.isDown() && mc.gameMode != null && mc.gameMode.isDestroying()) {
			this.idle = 0;
			return;
		}
		if (++this.idle > 4) {
			if (this.back.on()) {
				inv.setSelectedSlot(this.previous);
			}
			this.previous = -1;
		}
	}

	@Override
	protected void onDisable() {
		this.previous = -1;
	}
}
