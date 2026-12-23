package edu.cjsy.labres.service.dto;

import edu.cjsy.labres.domain.Reservation;

/** 归还结果：预约、逾期分钟数、本次扣分（<=0）与归还后信用分。 */
public record ReturnResult(Reservation reservation, long overdueMinutes, int penalty, int creditAfter) {
}
