package com.zsim.core.components;

import com.zsim.core.world.definitions.EvacuationExit;

public record EvacuationOrder(EvacuationExit exit) implements Component {
}
