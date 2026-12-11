package dev.asyncluna.zenith.core.integration.animalapi;

import dev.asyncluna.zenith.core.util.TextUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum AnimalApiType {
    CAT("cat"),
    DOG("dog"),
    BIRD("bird"),
    PANDA("panda"),
    RED_PANDA("redpanda"),
    KOALA("koala"),
    FOX("fox"),
    WHALE("whale"),
    DOLPHIN("dolphin"),
    KANGAROO("kangaroo"),
    RABBIT("rabbit"),
    LION("lion"),
    BEAR("bear"),
    FROG("frog"),
    DUCK("duck"),
    PENGUIN("penguin"),
    AXOLOTL("axolotl"),
    CAPYBARA("capybara"),
    HEDGEHOG("hedgehog"),
    TURTLE("turtle"),
    NARWHAL("narwhal"),
    SQUIRREL("squirrel"),
    FISH("fish"),
    HORSE("horse");

    private final String apiName;

    public static AnimalApiType fromApiName(String apiName) {
        for (AnimalApiType type : values()) {
            if (type.getApiName().equalsIgnoreCase(apiName)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Invalid animal type: " + apiName);
    }

    public String getFriendlyName() {
        return TextUtils.capitalizeFully(name().replace("_", " "));
    }
}
