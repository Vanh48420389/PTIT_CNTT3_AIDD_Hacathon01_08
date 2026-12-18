package com.tutorhub.dto;

public class ReportSummaryResponse {
  private final String from;
  private final String to;
  private final int completedCount;
  private final int cancelledCount;
  private final int cancellationRate;
  private final int revenue;

  public ReportSummaryResponse(
      String from,
      String to,
      int completedCount,
      int cancelledCount,
      int cancellationRate,
      int revenue) {
    this.from = from;
    this.to = to;
    this.completedCount = completedCount;
    this.cancelledCount = cancelledCount;
    this.cancellationRate = cancellationRate;
    this.revenue = revenue;
  }

  public String getFrom() { return from; }
  public String getTo() { return to; }
  public int getCompletedCount() { return completedCount; }
  public int getCancelledCount() { return cancelledCount; }
  public int getCancellationRate() { return cancellationRate; }
  public int getRevenue() { return revenue; }
}
