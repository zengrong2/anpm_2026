package com.wdkj.plugs.messageservenote.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.model.po.ServeMail;
import com.wdkj.plugs.model.po.ServeNote;
import com.wdkj.plugs.messageservenote.dao.IServeNoteDao;
import com.wdkj.plugs.messageservenote.service.IServeNoteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

/**
 * @ClassName PhysTopoServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class ServeNoteServiceImpl implements IServeNoteService {

    @Autowired
    private IServeNoteDao serveNoteDao;
    @Autowired
    private ISecretKeyService secretKeyService;
    @Override
    public PageList<ServeNote> getPage(List<Integer> orgIds, Integer creatorId, String datas, Integer orgId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<ServeNote>  page = serveNoteDao.getPage(orgIds,creatorId,datas,orgId,pageBounds);

        return page;
    }
    @Override
    public Integer saveOrUpdate(ServeNote note) {
        note.setTestPhon(secretKeyService.enAnddeByServer(note.getTestPhon(), 1));
        if(note.getId()==null){
            note.setCreateTime(new Date());
            serveNoteDao.save(note);
        }else{
            serveNoteDao.update(note);
        }
        return note.getId();
    }

    @Override
    public List<ServeNote> getNotesByName(String name, Integer orgId) {
        return serveNoteDao.getNotesByName(name,orgId);
    }

    @Override
    public Integer getByIds(String[] idss) {
        return serveNoteDao.getByIds(idss);
    }

    @Override
    public void delete(String[] idss) {
        serveNoteDao.delete( idss);
    }

    @Override
    public List<ServeMail> getByOrg(Integer orgId) {
        return serveNoteDao.getByOrg( orgId);
    }
}
