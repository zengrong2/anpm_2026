
package com.wdkj.plugs.backup.service.impl;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.backup.dao.mysql.IDataBackupsMapper;
import com.wdkj.plugs.backup.service.IDataBackupsService;
import com.wdkj.plugs.model.po.DatabaseBackup;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * @ClassName DataBackupsServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/3/22 17:06
 */
@Service
public class DataBackupsServiceImpl implements IDataBackupsService {
    @Autowired
    private IDataBackupsMapper dataBackupsMapper;
    @Override
    public void insert(DatabaseBackup backup) {
        dataBackupsMapper.insert(backup);
    }

    @Override
    public int updateBaseBackupsById(DatabaseBackup backup) {
        return dataBackupsMapper.updateBaseBackupsById(backup);
    }

    @Override
    public void updateBaseBackups(Integer id) {
        dataBackupsMapper.updateBaseBackups(id);
    }

    @Override
    public void updateByPath(String filePath) {
        dataBackupsMapper.updateByPath(filePath);
    }

	@Override
	public PageList<DatabaseBackup> list(Integer pageNo, Integer pageSize) {
		PageBounds pageBounds = new PageBounds(pageNo, pageSize);
		return (PageList<DatabaseBackup>)dataBackupsMapper.getBackupsList(pageBounds);
	}

	@Override
	public DatabaseBackup getById(String id) {
		return dataBackupsMapper.getById(id);
	}

    @Transactional(rollbackFor = Exception.class)
	@Override
	public void delete(String id) {
		dataBackupsMapper.delete(id);	
	}

    @Override
    public int getByPath(String filePath) {

        return dataBackupsMapper.getByPath(filePath);
    }
}

