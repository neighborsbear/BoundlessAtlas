package bear.boundlessatlas.server;

import bear.boundlessatlas.survey.Pin;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** {@code /atlasmark}: what a click on a shared place in the chat runs. Only ever changes the atlas of whoever runs it. */
final class MarkCommand {
    private static final String NAME = "atlasmark";

    private MarkCommand() {
    }

    static String line(Pin pin) {
        return "/" + NAME + " " + pin.dim() + " " + pin.x() + " " + pin.z() + " " + (pin.style() == Pin.ART ? pin.art() : pin.style()) + (pin.name().isEmpty() ? "" : " " + pin.name());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var style = Commands.argument("style", ResourceLocationArgument.id())
                .executes(c -> mark(c, ""))
                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> mark(c, StringArgumentType.getString(c, "name"))));
        dispatcher.register(Commands.literal(NAME).then(Commands.argument("dimension", ResourceLocationArgument.id())
                .then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("z", IntegerArgumentType.integer()).then(style)))));
    }

    private static int mark(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        // Either the number of an icon or the name of a decoration.
        ResourceLocation look = ResourceLocationArgument.getId(context, "style");
        boolean numbered = look.getPath().matches("\\d{1,2}");
        Pin pin = new Pin(ResourceLocationArgument.getId(context, "dimension"), IntegerArgumentType.getInteger(context, "x"), IntegerArgumentType.getInteger(context, "z"),
                numbered ? Integer.parseInt(look.getPath()) : Pin.ART, name.substring(0, Math.min(name.length(), Pin.MAX_NAME)), true, numbered ? "" : look.toString());
        boolean done = MapActions.edit(context.getSource().getPlayerOrException(), pin, false);
        context.getSource().sendSystemMessage(Component.translatable(done ? "message.boundless_atlas.pin_taken" : "message.boundless_atlas.no_atlas"));
        return done ? 1 : 0;
    }
}
