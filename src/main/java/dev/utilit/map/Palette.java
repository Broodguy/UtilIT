package dev.utilit.map;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * Map colours from the real block textures: the average of the texture on a block's top face,
 * tinted by biome where the game tints it. Works with resource packs and modded blocks.
 */
final class Palette {
	private record Entry(int color, int tint) {}

	private final Map<BlockState, Entry> byState = new IdentityHashMap<>();
	private final Map<Identifier, Integer> bySprite = new HashMap<>();
	private final List<BlockStateModelPart> parts = new ArrayList<>();
	private final RandomSource random = RandomSource.create(42);
	private Object models;

	/** True when the textures or models were reloaded since the last call (cached colours dropped). */
	boolean reloaded(Minecraft mc) {
		BlockStateModelSet set = mc.getModelManager().getBlockStateModelSet();
		if (set == this.models) {
			return false;
		}
		this.models = set;
		this.byState.clear();
		this.bySprite.clear();
		return true;
	}

	/** Opaque colour of the block's top, or 0 for blocks that draw nothing. */
	int block(BlockAndTintGetter level, BlockState state, BlockPos pos) {
		Entry e = this.byState.computeIfAbsent(state, this::compute);
		if (e.tint < 0 || e.color == 0) {
			return e.color;
		}
		BlockTintSource src = Minecraft.getInstance().getBlockColors().getTintSource(state, e.tint);
		return src == null ? e.color : multiply(e.color, src.colorInWorld(state, level, pos));
	}

	int fluid(BlockAndTintGetter level, FluidState fluid, BlockPos pos) {
		BlockState legacy = fluid.createLegacyBlock();
		Entry e = this.byState.computeIfAbsent(legacy, s -> {
			BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(s);
			return new Entry(this.sprite(model.particleMaterial().sprite()), -1);
		});
		if (fluid.is(FluidTags.WATER)) {
			return multiply(e.color, BiomeColors.getAverageWaterColor(level, pos));
		}
		return e.color;
	}

	private Entry compute(BlockState state) {
		if (state.isAir() || state.getRenderShape() == RenderShape.INVISIBLE) {
			return new Entry(0, -1);
		}
		BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
		this.parts.clear();
		this.random.setSeed(42);
		model.collectParts(this.random, this.parts);
		BakedQuad best = null;
		for (BlockStateModelPart part : this.parts) {
			for (BakedQuad q : part.getQuads(Direction.UP)) {
				best = q;
				break;
			}
			if (best == null) {
				for (BakedQuad q : part.getQuads(null)) {
					if (q.direction() == Direction.UP) {
						best = q;
						break;
					}
				}
			}
			if (best != null) {
				break;
			}
		}
		if (best == null) {
			for (BakedQuad q : this.parts.isEmpty() ? List.<BakedQuad>of() : this.parts.getFirst().getQuads(null)) {
				best = q;
				break;
			}
		}
		if (best != null) {
			return new Entry(this.sprite(best.materialInfo().sprite()), best.materialInfo().tintIndex());
		}
		return new Entry(this.sprite(model.particleMaterial().sprite()), -1);
	}

	/** Average of the opaque pixels of a sprite's source texture. */
	private int sprite(TextureAtlasSprite sprite) {
		Identifier name = sprite.contents().name();
		return this.bySprite.computeIfAbsent(name, n -> {
			Identifier file = n.withPath(p -> "textures/" + p + ".png");
			Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(file);
			if (res.isEmpty()) {
				return 0xFF808080;
			}
			try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
				long r = 0, g = 0, b = 0, wsum = 0;
				int[] pixels = img.getPixels();
				for (int c : pixels) {
					int a = c >>> 24;
					if (a < 24) {
						continue;
					}
					r += (long) ((c >> 16) & 0xFF) * a;
					g += (long) ((c >> 8) & 0xFF) * a;
					b += (long) (c & 0xFF) * a;
					wsum += a;
				}
				if (wsum == 0) {
					return 0;
				}
				return 0xFF000000 | (int) (r / wsum) << 16 | (int) (g / wsum) << 8 | (int) (b / wsum);
			} catch (Exception e) {
				return 0xFF808080;
			}
		});
	}

	static int multiply(int c, int tint) {
		int r = ((c >> 16) & 0xFF) * ((tint >> 16) & 0xFF) / 255;
		int g = ((c >> 8) & 0xFF) * ((tint >> 8) & 0xFF) / 255;
		int b = (c & 0xFF) * (tint & 0xFF) / 255;
		return (c & 0xFF000000) | (r << 16) | (g << 8) | b;
	}
}
