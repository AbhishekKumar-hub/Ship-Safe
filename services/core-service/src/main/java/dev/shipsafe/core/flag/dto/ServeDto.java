package dev.shipsafe.core.flag.dto;

import dev.shipsafe.evaluator.RolloutStrategy.Allocation;
import java.util.List;

/** What a matching rule gives out: one fixed variant, or a percentage split. Set exactly one. */
public record ServeDto(String variant, List<Allocation> split) {
}
