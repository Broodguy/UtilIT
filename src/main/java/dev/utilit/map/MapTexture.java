package dev.utilit.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

/** A GPU texture the canvas is uploaded into each frame, drawn with a normal GUI blit. */
public final class MapTexture {
	public final Identifier id;
	private TextureResources res;
	private NativeImage image;
	private int[] abgr = new int[0];
	private int[] uploaded = new int[0];
	private int w;
	private int h;

	public MapTexture(String name) {
		this.id = Identifier.fromNamespaceAndPath("utilit", name);
	}

	public void upload(Canvas c) {
		if (c.w <= 0 || c.h <= 0) {
			return;
		}
		if (this.res == null || c.w != this.w || c.h != this.h) {
			this.close();
			GpuDevice device = RenderSystem.getDevice();
			GpuTexture tex = device.createTexture(() -> "UtilIT " + this.id.getPath(), GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
				GpuFormat.RGBA8_UNORM, c.w, c.h, 1, 1);
			this.res = new TextureResources(tex, device.createTextureView(tex), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			Minecraft.getInstance().getTextureManager().registerProvider(this.id, new ExternalTextureProvider(this.res));
			this.image = new NativeImage(c.w, c.h, false);
			this.abgr = new int[c.w * c.h];
			this.uploaded = new int[0];
			this.w = c.w;
			this.h = c.h;
		}
		int[] src = c.px;
		if (java.util.Arrays.equals(src, this.uploaded)) {
			return;
		}
		if (this.uploaded.length != src.length) {
			this.uploaded = new int[src.length];
		}
		System.arraycopy(src, 0, this.uploaded, 0, src.length);
		for (int i = 0; i < this.abgr.length; i++) {
			int v = src[i];
			this.abgr[i] = (v & 0xFF00FF00) | ((v >> 16) & 0xFF) | ((v & 0xFF) << 16);
		}
		MemoryUtil.memIntBuffer(this.image.getPointer(), this.abgr.length).put(0, this.abgr);
		this.image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), this.res.texture());
	}

	public void close() {
		if (this.res != null) {
			Minecraft.getInstance().getTextureManager().release(this.id);
			this.res.close();
			this.res = null;
		}
		if (this.image != null) {
			this.image.close();
			this.image = null;
		}
	}
}
