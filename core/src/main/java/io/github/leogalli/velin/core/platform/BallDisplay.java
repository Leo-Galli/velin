package io.github.leogalli.velin.core.platform;

import java.util.UUID;

/**
 * Live ball visual owned by a {@link BallRenderer}.
 *
 * @param id stable identity of this display pair
 */
public record BallDisplay(UUID id) {
}
