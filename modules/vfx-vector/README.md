# Vector VFX module

Geometry-drawn special effects ported from the GameMaker library. These
**complement** Destination Sol's existing particle effects (`PartMan`,
`DSParticleEmitter`, the `.emitter` files) rather than replacing them: smoke,
fire and sparks stay on the particle system; this module adds the line/mesh
effects the engine has no equivalent for.

## What's here

| File | Source GML | Role |
|------|-----------|------|
| `LightningPath` / `LightningGeometry` | `draw_lightning_forked.gml` | Recursive, fading, metal-seeking forked lightning. Pure + deterministic. |
| `TrailRibbon` | `draw_trail.gml` | Tapering triangle-strip ribbon along any path (weapon swipes, comet tails, engine wash). Pure. |
| `MetalLocator` | the `collision_circle(..., metal, ...)` fork target | Nearest target lookup in a snapshot of eligible positions. |
| `VectorEffectsDrawer` | `bm_add` draws | Renders the geometry through the engine's `CommonDrawer` with additive glow. |
| `components/Trail`, `components/LightningBolt` | the `o_*` objects | ECS data describing an effect on an entity. |

## Design: pure geometry, thin draw

The generators are **pure functions** — no engine types beyond `Vector2`, no GL,
deterministic given a `Random`. That is what makes them unit-testable
(`LightningPathTest`, `TrailRibbonTest`) and reproducible from a seed for
replays. `VectorEffectsDrawer` and `LightningDrawable` use the existing `CommonDrawer`.

## Metal-seeking forks

In the original, half of all lightning forks chase the nearest metal via
`collision_circle`. Here that is the `MetalLocator` interface. Each system selects its own
targets and gives `MetalLocator.fromSnapshot` a copy of their positions.
The ambient and hazard effects use asteroids. The projectile effect includes
ships as well. The VFX module has no dependency on Gravity.

## Drawing it

Call `VectorEffectsDrawer` from a render hook that already has the camera matrix
bound (a `Drawable` on the emitting object, or a HUD pass). A 1xN white strip
texture works for lightning; a soft gradient strip reads best for trails. Use
`engine:fx` or a `core:` trail texture region.

## Debugging

Set `asteroidDemos=true` in [debugOptions.ini](../../engine/src/main/resources/debugOptions.ini) to enable the ambient asteroid-to-asteroid arc demonstration. Gameplay effects, including the charged asteroid hazard, run independently of this setting.

`VectorEffectsDrawer` logs a throttled heartbeat (≈1 in 120 draws) at DEBUG
under `org.destinationsol.modules.vfx`, reporting vertex and fork counts. The
development logging configuration is in `engine/src/main/resources/log4j2-debug.xml`.
To mute those messages, set the package level to INFO there.
