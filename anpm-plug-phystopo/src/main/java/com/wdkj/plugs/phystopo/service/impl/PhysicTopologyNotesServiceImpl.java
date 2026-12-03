package com.wdkj.plugs.phystopo.service.impl;

import com.wdkj.plugs.model.bo.PhysicTopologyNotesQuery;
import com.wdkj.plugs.model.po.PhysicTopologyNotesPO;
import com.wdkj.plugs.model.vo.PhysicTopologyNotesVo;
import com.wdkj.plugs.phystopo.dao.mysql.PhysicTopologyNotesMapper;
import com.wdkj.plugs.phystopo.service.IPhysicTopologyNotesService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/25
 * 描述：
 */
@Service
public class PhysicTopologyNotesServiceImpl implements IPhysicTopologyNotesService {

    @Resource
    private PhysicTopologyNotesMapper physicTopologyNotesMapper;


    @Override
    public PhysicTopologyNotesVo query(PhysicTopologyNotesQuery query) {
        List<PhysicTopologyNotesPO> list = physicTopologyNotesMapper.list(query);
        if (!CollectionUtils.isEmpty(list)) {
            PhysicTopologyNotesVo notesVo = new PhysicTopologyNotesVo();
            PhysicTopologyNotesPO physicTopologyNotesPO = list.get(0);
            BeanUtils.copyProperties(physicTopologyNotesPO, notesVo);
            return notesVo;
        }
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(PhysicTopologyNotesVo topologyNotes) {
        PhysicTopologyNotesQuery notesQuery = new PhysicTopologyNotesQuery();
        notesQuery.setUserId(topologyNotes.getUserId());
        notesQuery.setKey(topologyNotes.getKey());
        PhysicTopologyNotesPO physicTopologyNotesPO = physicTopologyNotesMapper.selectByPrimaryBySelective(notesQuery);

        PhysicTopologyNotesPO topologyNotesPO = new PhysicTopologyNotesPO();
        topologyNotesPO.setNotes(topologyNotes.getNotes());
        topologyNotesPO.setCoordinateX(null != topologyNotes.getCoordinateX() ? topologyNotes.getCoordinateX():0);
        topologyNotesPO.setCoordinateY(null != topologyNotes.getCoordinateY() ? topologyNotes.getCoordinateY():0);
        if (Objects.isNull(physicTopologyNotesPO)) {
            topologyNotesPO.setCreateTime(LocalDateTime.now());
            topologyNotesPO.setKey(topologyNotes.getKey());
            topologyNotesPO.setUserId(topologyNotes.getUserId());
            physicTopologyNotesMapper.insert(topologyNotesPO);
        } else {
            topologyNotesPO.setId(physicTopologyNotesPO.getId());
            physicTopologyNotesMapper.updateByPrimaryKeyBySelective(topologyNotesPO);
        }

    }
}
