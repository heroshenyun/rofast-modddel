package com.rofast.boot.modddels.view.inerfaze;

import com.rofast.boot.common.result.Result;
import com.rofast.boot.modddels.view.support.ScheduleSummary;

/**
 * 日程摘要 非强制，推荐使用
 */
public interface ISummarySchedule {

    /**
     * 按照参数摘要日程
     * @param param 摘要参数
     * @return list
     */
    Result<ScheduleSummary> summarySchedule(ScheduleSummary param);

}
