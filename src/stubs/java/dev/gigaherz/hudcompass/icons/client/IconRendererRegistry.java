package dev.gigaherz.hudcompass.icons.client;
import dev.gigaherz.hudcompass.icons.IIconData;
import dev.gigaherz.hudcompass.icons.IconDataSerializer;
public class IconRendererRegistry {
    public static <T extends IIconData<T>, R extends IIconRenderer<T>> R registerRenderer(IconDataSerializer<T> serializer, R renderer) { throw new AssertionError(); }
}
