package com.tutorhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

public class ExtendSessionRequest {
  private JsonNode extraHours;

  public JsonNode getExtraHours() { return extraHours; }
  public void setExtraHours(JsonNode extraHours) { this.extraHours = extraHours; }
}
