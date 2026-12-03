package com.zsim.core.components;

import com.zsim.core.zombie.ZombieVariant;

public record ZombieVariantComponent(
        ZombieVariant variant
) implements Component {
}
