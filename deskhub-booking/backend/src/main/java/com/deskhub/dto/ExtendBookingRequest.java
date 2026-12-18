package com.deskhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Keeps extraDays as raw JSON so non-integer values (e.g. "3" or 2.5) are rejected
 * instead of being coerced by Jackson.
 */
public class ExtendBookingRequest {
  private JsonNode extraDays;

  public Integer getExtraDays() {
    if (extraDays == null || !extraDays.isIntegralNumber() || !extraDays.canConvertToInt()) {
      return null;
    }
    return extraDays.intValue();
  }

  public void setExtraDays(JsonNode extraDays) {
    this.extraDays = extraDays;
  }
}
