package edu.cjsy.labres.service;

import edu.cjsy.labres.service.dto.TaskSummary;

/** 定时任务处理服务：处理未签到与逾期预约。 */
public interface ReservationTaskService {

    TaskSummary processDueTasks();
}
