package wild.visuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class LayoutScreen extends Screen {
    public LayoutScreen() { super(Text.literal("Rozmieszczenie")); }
    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) {}
    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        super.render(c, mx, my, delta);
        Gfx.center(c, "Przeciągaj elementy, kółkiem zmieniaj rozmiar, ESC zapisuje", width / 2f, height / 2f - 30, -1);
    }
    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        Layout.resize(mx, my, vertical);
        return true;
    }
    @Override
    public void removed() { Config.save(); }
    @Override
    public boolean shouldPause() { return false; }
}
