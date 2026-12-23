/**
 * Deterministic pure-Java association football simulation.
 *
 * <p>This module owns vectors, quaternions, ball state, forces, collisions, goal-line
 * geometry, and physics presets. It has no Bukkit, Paper, or NMS dependency.
 *
 * <p>World frame: {@code +Y} is up, {@code +Z} is the default attack direction, and
 * {@code +X} is the local right when facing {@code +Z}. One unit is one metre.
 * Magnus lift follows the right-hand product {@code omega cross velocity}.
 */
package io.github.leogalli.velin.physics;
