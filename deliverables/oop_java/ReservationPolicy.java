package edu.cjsy.labres.service.policy;

/** 预约规则策略接口：校验通过返回，不通过抛出业务异常。可替换为不同规则实现。 */
public interface ReservationPolicy {

    void validate(ReservationContext context);
}
