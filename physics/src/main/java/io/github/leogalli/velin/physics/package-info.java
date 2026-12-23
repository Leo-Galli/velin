/**
 * Deterministic pure-Java association football simulation.
 *
 * <p>This module owns vectors, quaternions, ball state, forces, ground contact, and
 * the fixed sub-tick integrator. It has no Bukkit, Paper, or NMS dependency.
 * Arena walls, goal frames, Magnus lift, and goal-line tests are applied by later
 * collision stages that reuse the same ball state and integrator clock.
 *
 * <p>World frame: {@code +Y} is up, {@code +Z} is the default attack direction, and
 * {@code +X} is the local right when facing {@code +Z}. One unit is one metre.
 */
package io.github.leogalli.velin.physics;
