package com.wdkj.plugs.probetask.service;

import com.wdkj.plugs.model.po.SysDialConfigDestIpNamePo;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/9/12
 * 描述：
 */
public interface ISysDialConfigDestIpNameServer {

    void updateTaskDestIpName();

    void batchAddCache(List<SysDialConfigDestIpNamePo> dataList);

    void addCache(SysDialConfigDestIpNamePo data);

}
