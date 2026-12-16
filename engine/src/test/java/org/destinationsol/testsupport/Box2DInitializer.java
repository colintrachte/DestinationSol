package org.destinationsol.testsupport;

import com.badlogic.gdx.physics.box2d.Box2D;
import com.badlogic.gdx.utils.GdxNativesLoader;
import org.junit.jupiter.api.BeforeAll;

/**
 * Use this for all tests which used Box2D in any case.
 */
public interface Box2DInitializer {

    @BeforeAll
    static void initBox2D(){
        // Body allocates native libGDX buffers even in isolated headless tests.
        GdxNativesLoader.load();
        Box2D.init();
    }
}
