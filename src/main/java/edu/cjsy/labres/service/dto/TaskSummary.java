package edu.cjsy.labres.service.dto;

/** 定时任务单次执行摘要。 */
public record TaskSummary(int noShowProcessed, int overdueMarked) {
}
