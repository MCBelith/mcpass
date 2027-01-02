package io.github.mcbelith.mcpass.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;
import java.util.Collection;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.stream.Stream;

/** The tools that create, read, edit and delete passes with their rewards. */
public final class PassRewardTools {

    private static final int MAX_PAGE = 999_999;
    private static final List<String> VALUES = List.of("name", "head_texture", "starts", "ends", "cost");

    private static final String COST_HELP = "Parts divided by spaces, as many as needed: points:1000, currency:star:5, "
        + "item:iron_ingot:22, and things to do: kill:zombie:10, mine:iron_ore|deepslate_iron_ore:50, place:stone:20, "
        + "collect:emerald:300, craft:bread:16, fish:any:5, eat:apple:3, walk_chunks:250, play_minutes:60. free is nothing";
    private static final String TIME_HELP = "now, none, a time from now such as 30d or 1d12h, a date such as 2027-02-01, or "
        + "2027-02-01T18:00";

    private static final String ITEM_HELP = "a plain item such as diamond:5; an item of a plugin by the name that "
        + "mcpass_list_reward_items gives, such as mcbackpack:backpack_27, never player_head or paper for it; an item with "
        + "data as in the give command, such as diamond_sword[custom_name='Excalibur',enchantments={sharpness:5}]; slot:10 "
        + "for one in the calling player's inventory; or hand for the one they hold";
    private static final String ITEMS = "\"items\":{\"type\":\"array\",\"items\":{\"type\":\"string\"},\"description\":"
        + "\"The rewards, one text for each, with a number in front to choose its place, such as 44=diamond:5. Each is "
        + ITEM_HELP + "\"}";

    private static final String PASS = string("pass", "The pass id, one word");
    private static final String PAGE = "\"page\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"The page, 1 when left out\"}";
    private static final String SETTINGS = string("name", "The name players see") + ","
        + string("head_texture", "Base64 head texture") + "," + string("starts", "When it starts: " + TIME_HELP) + ","
        + string("ends", "When it ends, none for no end: " + TIME_HELP) + ","
        + string("cost", "What every reward without its own cost costs. " + COST_HELP);

    private PassRewardTools() {
    }

    /**
     * Builds the tools.
     * @param port Does the work.
     * @return The tools.
     */
    public static List<AgentTool> all(PassRewardPort port) {
        return List.of(
            tool("mcpass_create_pass", "Create a pass, with its rewards in items. from_inventory copies the items at 10 to 16 and 18 to 44 of the "
                    + "calling player's inventory to page 1 as its rewards; the player keeps the items.",
                PASS + "," + SETTINGS + "," + ITEMS + ",\"from_inventory\":{\"type\":\"boolean\"}", "\"pass\"", true,
                (arguments, caller) -> port.create(player(caller), text(arguments, "pass"), values(arguments),
                    Boolean.parseBoolean(text(arguments, "from_inventory")), items(arguments))),
            tool("mcpass_list_reward_items", "List the items of plugins, such as backpacks, and the items in the calling "
                    + "player's inventory that can be a reward. Read it before you use an item that is not a plain one.",
                "", "", false, (arguments, caller) -> port.listItems(player(caller))),
            tool("mcpass_read_pass", "Read a pass: its rewards on one page with their numbers and costs, when it started, when "
                    + "it ends or that it has no end, and how far the calling player is.",
                PASS + "," + PAGE, "\"pass\"", false,
                (arguments, caller) -> port.read(player(caller), text(arguments, "pass"), page(arguments, 1))),
            tool("mcpass_edit_pass", "Change the name, head, start, end or default cost of a pass. Give only what changes.",
                PASS + "," + SETTINGS, "\"pass\"", true,
                (arguments, caller) -> port.edit(text(arguments, "pass"), values(arguments))),
            tool("mcpass_add_rewards", "Add rewards to a pass. Other rewards stay. Without items it copies everything at 10 to "
                    + "16 and 18 to 44 of the calling player's inventory, each to the same number.",
                PASS + "," + PAGE.replace(", 1 when left out", "; left out, there is always room") + "," + ITEMS + ","
                    + string("cost", "What each of the items costs, left out for the cost of the pass. " + COST_HELP),
                "\"pass\"", true,
                (arguments, caller) -> items(arguments).isEmpty()
                    ? port.capture(player(caller), text(arguments, "pass"), page(arguments, 0))
                    : port.add(player(caller), text(arguments, "pass"), page(arguments, 0), items(arguments),
                        text(arguments, "cost"))),
            tool("mcpass_edit_reward", "Change the cost, the item, or both, of rewards that are on a page of a pass.",
                PASS + "," + PAGE + "," + string("numbers", "Which rewards: 10, 10,12, 18-44 or all. 9 and 17 do not exist") + ","
                    + string("cost", "The new cost, or default for the cost of the pass. " + COST_HELP) + ","
                    + string("item", "The new item, or remove. It is " + ITEM_HELP),
                "\"pass\",\"numbers\"", true,
                (arguments, caller) -> port.editReward(player(caller), text(arguments, "pass"), page(arguments, 1),
                    text(arguments, "numbers"), text(arguments, "cost"), text(arguments, "item"))),
            tool("mcpass_delete_pass", "Delete a pass with its rewards for every player. This cannot be undone.",
                PASS, "\"pass\"", true, (arguments, caller) -> port.delete(text(arguments, "pass"))),
            tool("mcpass_unlock_reward", "Unlock a reward of the calling player's active pass, in any order. It takes the "
                    + "points, money and items the reward costs.",
                PAGE + ",\"number\":{\"type\":\"integer\",\"minimum\":10,\"maximum\":44}", "\"number\"", true,
                (arguments, caller) -> caller.playerUuid().map(uuid -> port.unlock(uuid, page(arguments, 1),
                    ToolArguments.integer(arguments, "number", 0, 0, 99)))
                    .orElseGet(() -> CompletableFuture.completedFuture(PassTools.NOT_A_PLAYER))));
    }

    private static AgentTool tool(String name, String description, String properties, String required, boolean changes,
                                  BiFunction<Map<String, Object>, ToolCaller, CompletableFuture<String>> work) {
        return new PassOrderTool(name, description, PassTools.schema(properties, required), List.of(PassTools.CATEGORY_ID),
            changes, work);
    }

    /** Takes only what the caller gave, so that a value left out is not cleared. */
    private static Map<String, String> values(Map<String, Object> arguments) {
        Map<String, String> values = new HashMap<>();
        for (String name : VALUES) {
            String value = text(arguments, name);
            if (!value.isBlank()) {
                values.put(name, value);
            }
        }
        return values;
    }

    /** Reads a list. Some models send one text with commas instead, which only data in brackets may hold. */
    private static List<String> items(Map<String, Object> arguments) {
        Object given = arguments.get("items");
        String text = text(arguments, "items");
        Stream<?> items = given instanceof Collection<?> list ? list.stream()
            : text.contains("[") ? Stream.of(text) : Stream.of(text.split("[,\\n]"));
        return items.map(item -> String.valueOf(item).trim()).filter(item -> !item.isEmpty()).toList();
    }

    private static UUID player(ToolCaller caller) {
        return caller.playerUuid().orElse(null);
    }

    private static int page(Map<String, Object> arguments, int fallback) {
        return ToolArguments.integer(arguments, "page", fallback, fallback, MAX_PAGE);
    }

    private static String text(Map<String, Object> arguments, String name) {
        return ToolArguments.text(arguments, name);
    }

    private static String string(String name, String description) {
        return "\"" + name + "\":{\"type\":\"string\",\"description\":\"" + description + "\"}";
    }
}
