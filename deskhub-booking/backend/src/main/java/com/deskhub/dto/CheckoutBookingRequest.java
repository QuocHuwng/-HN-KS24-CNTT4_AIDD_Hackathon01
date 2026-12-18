package com.deskhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Keeps cardReturned as raw JSON so non-boolean values (e.g. "true", "abc", 1)
 * are rejected with 400 instead of being coerced by Jackson.
 */
public class CheckoutBookingRequest {
  private JsonNode cardReturned;

  public Boolean getCardReturned() {
    if (cardReturned == null || !cardReturned.isBoolean()) {
      return null;
    }
    return cardReturned.booleanValue();
  }

  public void setCardReturned(JsonNode cardReturned) {
    this.cardReturned = cardReturned;
  }
}
