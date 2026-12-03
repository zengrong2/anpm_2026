package com.wdkj.plugs.pathtopo.service.impl;

import com.wdkj.plugs.core.resttemplate.AbstractCustomRestTemplate;
import com.wdkj.plugs.model.vo.GongHangIndexDataVo;
import com.wdkj.plugs.model.vo.NewPeertopeerTopologyVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PeertopeerTopologyRestTemplateAware extends AbstractCustomRestTemplate<NewPeertopeerTopologyVo> {

    protected static final Logger logger = LoggerFactory.getLogger(PeertopeerTopologyRestTemplateAware.class);

    public List<NewPeertopeerTopologyVo> postBatch(Object queryParam) {
        String url = "/peertopeertopology/findPeertopeerTopologyByIds";
        return super.batchPost(queryParam, url);
    }
}
