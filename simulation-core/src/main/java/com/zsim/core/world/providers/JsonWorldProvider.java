package com.zsim.core.world.providers;

import com.zsim.core.content.ContentLoader;
import com.zsim.core.world.definitions.WorldDefinition;

import java.util.Objects;

public final class JsonWorldProvider
        implements WorldProvider {

    private final ContentLoader contentLoader;
    private final String mapFile;

    public JsonWorldProvider(
            ContentLoader contentLoader,
            String mapFile
    ) {
        this.contentLoader =
                Objects.requireNonNull(contentLoader);

        this.mapFile =
                Objects.requireNonNull(mapFile);
    }

    @Override
    public WorldDefinition createWorld() {
        return contentLoader.loadMap(mapFile);
    }
}
