package com.wdkj.plugs.pathtopo.service.impl;

import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.resttemplate.AbstractCustomRestTemplate;
import com.wdkj.plugs.model.bo.PeertopeerTopologyQuery;
import com.wdkj.plugs.model.vo.GongHangIndexDataVo;
import com.wdkj.plugs.model.vo.PeertopeerTopologyVo;
import com.wdkj.plugs.utils.enu.TrendUrlEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/4/11
 * 描述：
 */
@Component
public class PathTopoPeerRestTemplateAware extends AbstractCustomRestTemplate<GongHangIndexDataVo> {

    protected static final Logger logger = LoggerFactory.getLogger(PathTopoPeerRestTemplateAware.class);


    public List<GongHangIndexDataVo> postBatch(Object queryParam) {
        String url = "/peertopeertopology/newGetRouteTopologys";
        return super.batchPost(queryParam, url);
    }

    public GongHangIndexDataVo postOne(Object queryParam) {

        String url = "/peertopeertopology/newGetRouteTopologys";
        return post(queryParam, url);
    }

    public GongHangIndexDataVo queryVirtualHostNode(Object queryParam) {
        String url = TrendUrlEnum.VIRTUAL_HOST_NODE_URL.getUrl();
        return post(queryParam, url);
    }

    public Map<String,GongHangIndexDataVo> batchQueryVirtualHostNode(Object queryParam) {
        String url = TrendUrlEnum.BATCH_VIRTUAL_HOST_NODE_URL.getUrl();
        return postMap(queryParam, url);
    }

    public GongHangIndexDataVo postBatchPeertopeerTopology(Object queryParam) {
        String url = "/peertopeertopology/findPeertopeerTopologyByIds";
        return post(queryParam, url);
    }

}
