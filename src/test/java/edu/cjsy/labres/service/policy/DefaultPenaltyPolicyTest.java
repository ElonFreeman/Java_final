package edu.cjsy.labres.service.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.FixedEquipment;
import edu.cjsy.labres.domain.PortableEquipment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DefaultPenaltyPolicy 信用处罚策略单元测试")
class DefaultPenaltyPolicyTest {

    private final DefaultPenaltyPolicy policy = new DefaultPenaltyPolicy();
    private final Equipment fixed = new FixedEquipment(1L, "F-01", "示波器", "仪器", 1L, null);
    private final Equipment portable = new PortableEquipment(2L, "P-01", "投影仪", "多媒体", 1L, null);

    @Test
    @DisplayName("UT-PEN-01 未签到固定扣 10 分")
    void noShowPenalty() {
        assertEquals(-10, policy.noShowPenalty());
    }

    @Test
    @DisplayName("UT-PEN-02 未逾期不扣分")
    void notOverdue() {
        assertEquals(0, policy.overduePenalty(fixed, 0));
        assertEquals(0, policy.overduePenalty(portable, -5));
    }

    @Test
    @DisplayName("UT-PEN-03 逾期不足 1 小时按 1 小时计，且按设备类型区分费率")
    void overduePartialHour() {
        assertEquals(-2, policy.overduePenalty(fixed, 1));
        assertEquals(-2, policy.overduePenalty(fixed, 60));
        assertEquals(-4, policy.overduePenalty(fixed, 61));

        assertEquals(-5, policy.overduePenalty(portable, 1));
        assertEquals(-5, policy.overduePenalty(portable, 60));
        assertEquals(-10, policy.overduePenalty(portable, 61));
        assertEquals(-15, policy.overduePenalty(portable, 180));
    }

    @Test
    @DisplayName("UT-PEN-04 单次逾期扣分封顶 20 分")
    void overduePenaltyCap() {
        assertEquals(-20, policy.overduePenalty(portable, 240));
        assertEquals(-20, policy.overduePenalty(portable, 600));
        assertEquals(-20, policy.overduePenalty(fixed, 600));
        assertEquals(-20, policy.overduePenalty(fixed, 1000));
    }
}
