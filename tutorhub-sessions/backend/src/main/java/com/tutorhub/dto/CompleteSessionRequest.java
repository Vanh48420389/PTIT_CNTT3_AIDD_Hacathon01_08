package com.tutorhub.dto;

import com.fasterxml.jackson.databind.JsonNode;

public class CompleteSessionRequest {
  private JsonNode pointsUsed;
  private JsonNode actualHours;

  public JsonNode getPointsUsed() { return pointsUsed; }
  public void setPointsUsed(JsonNode pointsUsed) { this.pointsUsed = pointsUsed; }

  public JsonNode getActualHours() { return actualHours; }
  public void setActualHours(JsonNode actualHours) { this.actualHours = actualHours; }
}
