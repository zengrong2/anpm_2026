package com.wdkj.plugs.nettool.service.impl;

import cn.hutool.core.map.MapUtil;
import com.alibaba.fastjson.JSONObject;
import com.wdkj.plugs.exception.BusinessException;
import com.wdkj.plugs.nettool.service.IToolOperationServer;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/21
 * 描述：
 */
@Service
public class ToolOperationServerImpl implements IToolOperationServer {

    private static Logger log = LoggerFactory.getLogger(ToolOperationServerImpl.class);


    @Autowired
    @Qualifier("gaussDataSource")
    public DataSource gaussDataSource;


    @Autowired
    @Qualifier("clickDataSource")
    public DataSource clickDataSource;


    // 密钥字符串（应与前端使用的完全相同）
    private static final String SECRET_KEY_STRING = "nettool_tool_exec";
    private static final String TOOL_REQUEST_KEY = "904B6943582852DAD7CB86368B55AAB1";

    /**
     * 解密前端发送的 Base64 密文（IV+密文）
     *
     * @param base64Combined 前端传来的 Base64 字符串
     * @return 解密后的明文
     */
    private String decrypt(String base64Combined) throws Exception {
        // 1. 从固定密钥字符串派生 AES 密钥（SHA-256）
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] keyBytes = digest.digest(SECRET_KEY_STRING.getBytes(StandardCharsets.UTF_8));
        SecretKey secretKey = new SecretKeySpec(keyBytes, "AES");

        // 2. Base64 解码
        byte[] combined = Base64.getDecoder().decode(base64Combined);

        // 3. 分离 IV (前12字节) 和密文
        byte[] iv = new byte[12];
        byte[] ciphertext = new byte[combined.length - 12];
        System.arraycopy(combined, 0, iv, 0, 12);
        System.arraycopy(combined, 12, ciphertext, 0, combined.length - 12);

        // 4. 解密
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        // Tag长度128位
        GCMParameterSpec gcmSpec = new GCMParameterSpec(128, iv);
        cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec);
        byte[] plainBytes = cipher.doFinal(ciphertext);
        return new String(plainBytes, StandardCharsets.UTF_8);
    }

    @Override
    public Map<String, Object> toolDb(Map<String, Object> param, HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        result.put("currentPage", 1);
        result.put("totalLines", 0);
        result.put("totalPages", 0);
        result.put("lines", Collections.EMPTY_LIST);

        String header = request.getHeader("TOOL-REQUEST-KEY");
        if (StringUtils.isBlank(header) || !StringUtils.equals(header, TOOL_REQUEST_KEY)) {
            result.put("error", "请求不合法");
            return result;
        }
        if (CollectionUtils.isEmpty(param)) {
            result.put("error", "参数不合法");
            return result;
        }
        try {
            String paramType = MapUtil.getStr(param, "type");
            String paramPage = MapUtil.getStr(param, "page");
            String paramPageSize = MapUtil.getStr(param, "pageSize");
            String paramTool = MapUtil.getStr(param, "tool");

            String decryptParamType = decrypt(paramType);
            String decryptParamPage = decrypt(paramPage);
            String decryptParamPageSize = decrypt(paramPageSize);
            String decryptParamTool = decrypt(paramTool);

            JSONObject jsonObject = new JSONObject();
            jsonObject.put("type", decryptParamType);
            jsonObject.put("page", decryptParamPage);
            jsonObject.put("pageSize", decryptParamPageSize);
            jsonObject.put("tool", decryptParamTool);
            return toolDb(jsonObject);
        } catch (Exception e) {
            log.warn("查询SQL不正确", e);
            result.put("error", "查询SQL不正确");
        }
        return result;
    }

    private Map<String, Object> toolDb(JSONObject jsonObject) {
        Integer type = jsonObject.getInteger("type");
        if (Objects.isNull(type)) {
            BusinessException.to("Type 不能为空");
        }
        String tool = jsonObject.getString("tool");
        if (StringUtils.isBlank(tool)) {
            BusinessException.to("tool 不能为空");
        }
        Integer page = jsonObject.getInteger("page");
        Integer pageSize = jsonObject.getInteger("pageSize");
        if (Objects.isNull(page)) {
            page = 1;
        }
        if (Objects.isNull(pageSize)) {
            pageSize = 10;
        }
        if (pageSize > BaseConstant.FIGURE_100) {
            pageSize = BaseConstant.FIGURE_100;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("currentPage", page);
        result.put("totalLines", 0);
        result.put("totalPages", 0);
        result.put("lines", Collections.EMPTY_LIST);
        if (isNotLegalSql(tool)) {
            result.put("error", "SQL 不合法，只能是查询语句");
            return result;
        }
        JdbcTemplate template = getJdbcTemplate(type);
        String sql = getTotalCountSql(tool);
        log.info("执行的SQL语句：{}", sql);
        Integer total = template.queryForObject(sql, Integer.class);
        if (total <= 0) {
            return result;
        }
        result.put("totalLines", total);
        result.put("totalPages", getTotalPages(total, pageSize));
        sql = getSql(tool, page, pageSize);
        if (isNotLegalSql(sql)) {
            result.put("error", "SQL 不合法，只能是查询语句");
            return result;
        }
        log.info("执行的SQL语句：{}", sql);
        List<Map<String, Object>> maps = template.queryForList(sql);
        if (!CollectionUtils.isEmpty(maps)) {
            result.put("lines", maps);
        }
        return result;
    }


    /***
     * 不能是 "insert","update",","delete",
     */
    private boolean isNotLegalSql(String sql) {
        return StringUtils.containsAnyIgnoreCase(sql, "insert", "update", "delete", "drop", "alter");
    }

    private String getTotalCountSql(String tool) {
        String s = tool;
        int limit = StringUtils.lastIndexOfIgnoreCase(tool, "limit");
        if (limit > 0) {
            s = tool.substring(0, limit);
        }
        limit = StringUtils.lastIndexOfIgnoreCase(s, "order");
        if (limit > 0) {
            s = s.substring(0, limit);
        }
        int from = StringUtils.indexOfIgnoreCase(s, "from");
        String select = s.substring(from);

        return "select count(1) " + select;
    }

    private String getSql(String sql, Integer pageNo, Integer pageSize) {
        int limit = StringUtils.lastIndexOfIgnoreCase(sql, "limit");
        if (limit < 0) {
            return sql + " limit " + getOffset(pageNo, pageSize) + "," + pageSize;
        }
        return sql;
    }

    public int getOffset(Integer pageNo, Integer pageSize) {
        return pageNo >= 1 ? (pageNo - 1) * pageSize : 0;
    }

    private JdbcTemplate getJdbcTemplate(Integer type) {
        return new JdbcTemplate(type == 1 ? gaussDataSource : clickDataSource);
    }

    public int getTotalPages(Integer totalCount, Integer limit) {
        if (totalCount <= 0) {
            return 0;
        } else if (limit <= 0) {
            return 0;
        } else {
            int count = totalCount / limit;
            if (totalCount % limit > 0) {
                ++count;
            }

            return count;
        }
    }

}
