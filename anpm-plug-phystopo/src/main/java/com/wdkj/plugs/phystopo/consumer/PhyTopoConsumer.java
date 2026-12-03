package com.wdkj.plugs.phystopo.consumer;

import com.google.common.collect.Lists;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.vo.topo.PhySetting;
import com.wdkj.plugs.phystopo.dao.mysql.IPhysTopoLinksDao;
import com.wdkj.plugs.phystopo.service.IPhysTopoLinksService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * @ClassName NetToolConsumer
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/8/4 15:59
 */
@Component
public class PhyTopoConsumer implements Consumer<String> {

    private static Logger log = LoggerFactory.getLogger(PhyTopoConsumer.class);

    @Autowired
    private IPhysTopoLinksService physTopoLinksService;
    @Resource
    private IPhysTopoLinksDao physTopoLinksDao;

    //    @KafkaListener(topics = {"${spring.kafka.topic.lldpSync:LLDP_SYNC}"})
//    public void onMessage(ConsumerRecord<?, ?> record) {
    @Override
    public void accept(String value) {
        try {
//            Object value = record.value();
            // value 设备号
            log.info("---------接收kafka-value:" + value);
            if (StringUtils.isNotBlank(value)) {

                Integer devId = Integer.valueOf(value);
                List<Integer> devIds = Lists.newArrayList(devId);
                List<Device> devicesByIds = physTopoLinksDao.findDevicesByIds(devIds);

                Integer phySettingState = 0;
                List<Integer> orgIds = Lists.newArrayList();
                if (CollectionUtils.isEmpty(devicesByIds)) {
                    log.error("自动同步物理拓扑图，设备ID，查询为空：{}", devId);
                    phySettingState = 0;
                } else {
                    orgIds = devicesByIds.stream().map(Device::getOrgId).collect(Collectors.toList());
                    log.info("---------查询设备组织" + orgIds);
                    // 查询该用户同步类型
                    PhySetting phySetting = physTopoLinksDao.getSetting(orgIds.get(0));
                    if (Objects.nonNull(phySetting)) {
                        phySettingState = phySetting.getSetting();
                    } else {
                        phySettingState = 0;
                    }
                }
                if (phySettingState == 0) {
                    // setting 0：自动同步 1：手动同步 默认自动同步
                    log.info("---------自动同步中");
                    physTopoLinksService.updateLinks(null, orgIds, null);
                } else {
                    // 手动同步中 只有手动点击同步操作才行
                    log.info("---------手动同步中");
                    physTopoLinksService.updateManualLinks(null, orgIds, null);
                }
            }
        } catch (Exception e) {
            log.error("TopoConsumer-onMessage-error:{}", e.getMessage(), e);
        }
    }

//    @Override
//    public void accept(String message) {
//        log.info("---------接收kafka-value:{}", message);
//        if (Objects.nonNull(message)) {
//            DialTestResult dialTestResult = JsonUtils.json2pojo(message, DialTestResult.class);
//            CacheUtil.put(dialTestResult.getTokenId() + "_" + dialTestResult.getServeType(), dialTestResult, 43200 * 1000);
//        }
//    }

}
