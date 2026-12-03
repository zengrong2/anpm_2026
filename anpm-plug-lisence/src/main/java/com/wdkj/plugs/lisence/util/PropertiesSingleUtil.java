package com.wdkj.plugs.lisence.util;

import com.wdkj.plugs.utils.enu.MessageEnum;

import java.io.*;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_3;

/**
 * 类名： PropertiesSingleUtil
 * 描述：单例读取Properties
 * 作者：xiongmenghui
 * 时间：2016-6-28 上午11:39:34
 *
 */
public class PropertiesSingleUtil {

	/** Properties对象MAP */
	private static Map<String, Object> singleMap = new ConcurrentHashMap<String, Object>();

	/** Properties文件名称 general-conf.properties */
	public final static String GENERAL_CONF_FNAME = "lisence.properties";


	/** redis缓存 end */
	private PropertiesSingleUtil() {}

	
	/**
	 * 描述：根据文件名初始化单例的Properties对象
	 * 作者：xiongmenghui
	 * 日期：2016-6-28 上午11:54:37
	 * @param fileName
	 * @return
	 */
	public static Object getPropertiesInstance(String fileName) throws Exception {
		Object properties = singleMap.get(fileName);

		if(properties == null) {
			properties = getInstance(fileName);
		}
		return properties;
	}

	/**
	 * 描述：根据文件名初始化单例的Properties对象
	 * 作者：xiongmenghui
	 * 日期：2016-6-28 上午11:54:37
	 * @param fileName
	 * @return
	 */
	public static Properties getInstance(String fileName) throws Exception {
//			properties = PropertiesUtil.getProperties(PropertiesSingleUtil.class, fileName);
		Properties properties = readFileConfig(fileName);
        if(properties==null) throw new Exception(fileName+ MessageEnum.FILE_ERROR.lable());
		singleMap.put(fileName, properties);
		return properties;
	}

	
	/**
	 * 描述：根据Properties文件名、key，获取Properties属性的值
	 * 作者：xiongmenghui
	 * 日期：2016-6-28 上午11:56:46
	 * @param fileName Properties文件名
	 * @param key
	 * @return
	 */
	public static String getProperty(String fileName, String key) throws Exception {
		return ((Properties) PropertiesSingleUtil.getPropertiesInstance(fileName)).getProperty(key);
	}
	
	/**
	 * 描述：根据Properties文件名、key，获取Properties属性的值；该方法默认读取general-conf.properties文件
	 * 作者：xiongmenghui
	 * 日期：2016-6-28 上午11:56:46
	 * @param key
	 * @return
	 */
	public static String getProperty(String key) throws Exception {
		return ((Properties) PropertiesSingleUtil.getPropertiesInstance(PropertiesSingleUtil.GENERAL_CONF_FNAME)).getProperty(key);
	}


	public static Properties readFileConfig(String path) {
		String abs_path = "";

		File directory = new File("");// 设定为当前文件夹
		String p = "";
		try {
			p = directory.getAbsolutePath() + File.separator;// 获取绝对路径
			abs_path = p + path;
			String content = readToString(abs_path);
			if (content != null && content.length() > FIGURE_3) {
				Properties properties = new Properties();
				String[] strs = content.split("\n");
				for (int i = 0; i < strs.length; i++) {
					String[] strs1 = strs[i].split("=");
					if (strs1.length == 2) {
						String key = trim(strs1[0]);
						String value = trim(strs1[1]);

						properties.setProperty(key, value);
					}
				}
				return properties;
			} else
				System.out.println("File not found: " + abs_path);
		} catch (Exception e) {
			System.out.println("读取配置文件" + abs_path + "发生了错误：" + e.getMessage());
		}

		return null;
	}


	public static String readToString(String fileName) {
		String encoding = "UTF-8";
		File file = new File(fileName);
		Long filelength = file.length();
		byte[] filecontent = new byte[filelength.intValue()];
		try {
			FileInputStream in = new FileInputStream(file);
			in.read(filecontent);
			in.close();
		} catch (FileNotFoundException e) {
			e.printStackTrace();
		} catch (IOException e) {
			e.printStackTrace();
		}
		try {
			return new String(filecontent, encoding);
		} catch (UnsupportedEncodingException e) {
			System.err.println("The OS does not support " + encoding);
			e.printStackTrace();
			return null;
		}
	}


	public static String trim(String str) {
		str = str.replaceAll("[\r\n]", "");
		str = str.replaceAll("^\\s", "");
		str = str.replaceAll("\\s$", "");
		return str;
	}
}
