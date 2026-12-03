package com.wdkj.plugs.phystopo.service;

import com.wdkj.plugs.model.bo.PhysicTopologyNotesQuery;
import com.wdkj.plugs.model.po.PhysicTopologyNotesPO;
import com.wdkj.plugs.model.vo.PhysicTopologyNotesVo;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/25
 * 描述：
 */
public interface IPhysicTopologyNotesService {

    PhysicTopologyNotesVo query(PhysicTopologyNotesQuery query);


    void save(PhysicTopologyNotesVo topologyNotes);
}
