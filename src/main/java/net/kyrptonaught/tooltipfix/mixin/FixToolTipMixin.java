package net.kyrptonaught.tooltipfix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.kyrptonaught.tooltipfix.Helper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(GuiGraphicsExtractor.class)
public abstract class FixToolTipMixin {

    @Shadow
    public abstract int guiWidth();

    @ModifyVariable(method = "tooltip", at = @At(value = "HEAD"), index = 2, argsOnly = true)
    public List<ClientTooltipComponent> makeListMutable(List<ClientTooltipComponent> value) {
        return new ArrayList<>(value);
    }

    @Inject(method = "tooltip", at = @At(value = "HEAD"))
    public void fix(Font font, List<ClientTooltipComponent> components, int x, int y, ClientTooltipPositioner positioner, @Nullable Identifier style, int linesBeforeExtraSpace, CallbackInfo ci) {
        Helper.newFix(components, font, x, guiWidth());
    }

    @ModifyExpressionValue(method = "tooltip", at = @At(value = "INVOKE", target = "Lorg/joml/Vector2ic;x()I"))
    public int modifyRenderX(int value, Font font, List<ClientTooltipComponent> components, int x) {
        return Helper.shouldFlip(components, font, x);
    }
}
