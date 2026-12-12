# Smart Particles for Minecraft 1.7.10 Forge

Smart Particles is a client-side mod with two independent controls. Install the Forge JAR in your mods folder. No extra mods are required.

## Configuration

Open **Mods → Smart Particles → Config** or edit `config/smartparticles.cfg` with the game closed.

| Option | Default | Effect |
| --- | --- | --- |
| `enableParticleLimit` | `true` | Enforces a global cap across particle layers. Turn this off if another mod manages capacity. |
| `particleLimit` | `4000` | Maximum number to keep when the cap is enabled. Zero clears all layers. |
| `smartCameraCulling` | `true` | Removes distant effects outside the camera view, even when the global cap is disabled. |

Vanilla 1.7.10 replaces the oldest particle when a layer reaches 4,000. Smart Particles runs after that step. Raising the global cap allows more particles across layers or with a separate capacity mod. It cannot restore particles the game already removed.

With the global cap enabled, nearby particles have priority. Disabling camera culling still lets the cap favor visible effects when the client is over budget. Disable both options to leave the lists untouched.

## 7.10.10 changes

- The global limit can now be disabled without changing its saved value.
- Botania r1.8-249 uses the same wisp class for the Unstable Beacon and other effects. Smart Camera Culling leaves those wisps alone so they can move into view. They still count toward the global limit.
- Selection buffers are reused and allocated only when the actual particle count exceeds the enabled limit. Surviving particles retain their order.

## License

MIT. You can use Smart Particles in modpacks.
