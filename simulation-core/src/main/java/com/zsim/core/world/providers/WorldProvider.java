package com.zsim.core.world.providers;

import com.zsim.core.world.definitions.WorldDefinition;

public interface WorldProvider {

    WorldDefinition createWorld();
}