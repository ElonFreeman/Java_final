package edu.cjsy.labres.service;

import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.service.dto.ReturnResult;
import java.time.LocalDateTime;
import java.util.List;

/** 预约业务接口。 */
public interface ReservationService {

    Reservation reserve(long userId, long equipmentId, LocalDateTime start, LocalDateTime end);

    Reservation cancel(long userId, long reservationId);

    Reservation checkIn(long userId, long reservationId);

    ReturnResult finish(long userId, long reservationId);

    List<Reservation> listMine(long userId);

    List<Reservation> listAll();
}
