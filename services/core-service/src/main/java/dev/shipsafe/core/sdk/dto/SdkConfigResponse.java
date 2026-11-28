package dev.shipsafe.core.sdk.dto;

import java.util.List;

/** Everything for one environment. version changes whenever any flag in it changes. */
public record SdkConfigResponse(long version, List<SdkFlagDto> flags) {
}
