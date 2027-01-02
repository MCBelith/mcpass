package io.github.mcbelith.mcpass.common.central;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.model.SimpleMCPass;
import io.github.mcbelith.mcpass.common.model.SimpleMCPassDefinition;
import io.github.mcengine.mclibs.api.account.Account;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Reads the JSON the central server answers with. A missing or null field reads
 * as its default.
 */
final class CentralPassJson {

    private CentralPassJson() {
    }

    /**
     * Reads a pass.
     * @param json The JSON object.
     * @param requested The account the request was for, used when the answer names none.
     * @return The pass.
     */
    static MCPass pass(JsonElement json, Account requested) {
        JsonObject o = json.getAsJsonObject();
        String type = field(o, "accountType", null, JsonElement::getAsString);
        String uuid = field(o, "accountUuid", null, JsonElement::getAsString);
        return new SimpleMCPass(field(o, "id", -1L, JsonElement::getAsLong),
            type == null || uuid == null ? requested : new Account(type, UUID.fromString(uuid)),
            o.get("mcpassId").getAsString(),
            field(o, "active", false, JsonElement::getAsBoolean),
            field(o, "points", 0, JsonElement::getAsInt),
            field(o, "timeEnd", null, CentralPassJson::instant),
            field(o, "level", 0, JsonElement::getAsInt));
    }

    /**
     * Reads a pass definition.
     * @param json The JSON object.
     * @return The definition.
     */
    static MCPassDefinition definition(JsonElement json) {
        JsonObject o = json.getAsJsonObject();
        return new SimpleMCPassDefinition(o.get("id").getAsString(),
            field(o, "headTexture", "", JsonElement::getAsString),
            field(o, "currency", "", JsonElement::getAsString),
            field(o, "levelCost", 0L, JsonElement::getAsLong),
            field(o, "maxLevel", 0, JsonElement::getAsInt),
            field(o, "name", "", JsonElement::getAsString));
    }

    /**
     * Reads every element of an array.
     * @param json The JSON array.
     * @param parser Reads one element.
     * @param <T> The value type.
     * @return The values.
     */
    static <T> List<T> list(JsonElement json, Function<JsonElement, T> parser) {
        List<T> values = new ArrayList<>();
        json.getAsJsonArray().forEach(element -> values.add(parser.apply(element)));
        return values;
    }

    /**
     * Reads an optional field.
     * @param o The JSON object.
     * @param name The field name.
     * @param fallback The value of a missing or null field.
     * @param parser Reads the field.
     * @param <T> The value type.
     * @return The value.
     */
    static <T> T field(JsonObject o, String name, T fallback, Function<JsonElement, T> parser) {
        JsonElement value = o.get(name);
        return value == null || value.isJsonNull() ? fallback : parser.apply(value);
    }

    /** Reads an ISO-8601 instant, null when it is not one. */
    private static Instant instant(JsonElement value) {
        try {
            return Instant.parse(value.getAsString());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
