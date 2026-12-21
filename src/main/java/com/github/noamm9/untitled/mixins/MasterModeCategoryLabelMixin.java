package com.github.noamm9.untitled.mixins;

import com.github.noamm9.ui.clickgui.components.CategoryPanel;
import com.github.noamm9.ui.clickgui.enums.CategoryType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.github.noamm9.ui.clickgui.ClickGuiScreen;

@Mixin(CategoryPanel.class)
public class MasterModeCategoryLabelMixin {
    // The host starts every panel on one row, putting the ninth beyond the viewport.
    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void gardenPanelPosition(CategoryType category, int x, int y, ClickGuiScreen screen, CallbackInfo ci) {
        if (!category.name().equals("GARDEN")) return;
        CategoryPanel panel = (CategoryPanel) (Object) this;
        panel.setX(20 + 5 * 122);
        panel.setY(230);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lcom/github/noamm9/ui/clickgui/enums/CategoryType;name()Ljava/lang/String;"), remap = false)
    private String crits$categoryLabel(CategoryType category) {
        if (category.name().equals("GARDEN")) return "Garden";
        return category.name().equals("MASTERMODE") ? "Master Mode" : category.name();
    }
}
