package kz.alish.craftofon.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import kz.alish.craftofon.Craftofon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Текстура для фото и видео со сглаживанием. */
public final class Shapes {
	private Shapes() {
	}

	public static final class Smooth extends DynamicTexture {
		public Smooth(String name, NativeImage img) {
			super(() -> name, img);
			this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		}
	}
}
