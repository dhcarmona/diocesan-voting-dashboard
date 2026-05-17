package org.iecr.voting.dto;

public record OptionCount(Long optionId, String label, long voteCount, double percentage, boolean isAffirmative, String color) {
}
