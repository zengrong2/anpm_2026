package com.wdkj.plugs.alarm.degradation.path.utils;

import com.wdkj.plugs.model.bo.analysis.CaseData;
import com.wdkj.plugs.model.bo.analysis.ImageConfigData;
import com.wdkj.plugs.model.bo.analysis.TableData;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.*;
import org.apache.xmlbeans.XmlCursor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;

import java.awt.*;
import java.beans.BeanInfo;
import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.io.*;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;

/**
 * @author yuyue
 */
public class WordUtils {

	public static void imageToWord(XWPFDocument document, Map<String, String> imagePathMap, ImageConfigData config, boolean skip) throws IOException {
		try {
			try {
				int i = 0;
				for (XWPFParagraph paragraph : document.getParagraphs()) {
					for (XWPFRun run : paragraph.getRuns()) {
						String text = run.getText(0);
						for (String key : imagePathMap.keySet()) {
							if (text != null && text.contains(key)) {
								// 在找到匹配的文本后，在当前段落中插入图片
								run.setText("", 0);
								File file = new File(imagePathMap.get(key));
								InputStream imageStream = new FileInputStream(file);
								XWPFPicture picture = run.addPicture(imageStream, Document.PICTURE_TYPE_JPEG, imagePathMap.get(key), Units.toEMU(config.getWidth()), Units.toEMU(config.getHeight()));
								// 设置图片插入模式为悬浮
//								setImageType(picture.getCTPicture());
//								ext.setAny(new byte[] { 0x01, 0x00, 0x00, 0x00 });

//								if (i == 0 && skip) {
//									picture = run.addPicture(imageStream, Document.PICTURE_TYPE_JPEG, imagePathMap.get(key), Units.toEMU(config.getWidth()), Units.toEMU(config.getHeight()));
//									setImageType(picture.getCTPicture());
//								}
//								imageStream.close();
								i++;
							}
						}

					}
				}
			} catch (IOException | InvalidFormatException e) {
				e.printStackTrace();
			}
//			FileOutputStream os = new FileOutputStream(docPath);
//			document.write(os);
//			os.flush();
//			os.close();
		} catch (Exception e) {
			e.printStackTrace();
		} finally {
//			if(is !=null){
//				is.close();
//			}
		}
	}

//	private static void setImageType(CTPicture ctPicture){
//		CTNonVisualDrawingProps nvdp = ctPicture.getNvPicPr().addNewCNvPr();
//		CTOfficeArtExtensionList extList = nvdp.addNewExtLst();
//		CTOfficeArtExtension ext = extList.addNewExt();
//		ext.setUri("{C90F4E9A-23B9-44CE-AB7A-FF412251B6EA}");
//	}

	public static void imageToWord(String docPath, String imagePath, String key, double ratio) throws IOException {
		InputStream is = null;
		try {
			is = new FileInputStream(docPath);
			XWPFDocument document = new XWPFDocument(is);
			File file = new File(imagePath);
			Image image = Toolkit.getDefaultToolkit().getImage(file.getAbsolutePath());
			double width = image.getWidth(null) * ratio;
			double height = image.getHeight(null) * ratio;
			try {
				InputStream imageStream = new FileInputStream(file);
				for (XWPFParagraph paragraph : document.getParagraphs()) {
					for (XWPFRun run : paragraph.getRuns()) {
						String text = run.getText(0);
						if (text != null && text.contains(key)) {
							// 在找到匹配的文本后，在当前段落中插入图片
							run.setText("", 0);
							run.addPicture(imageStream, Document.PICTURE_TYPE_JPEG, imagePath, Units.toEMU(width), Units.toEMU(height));
							break;
						}
					}
				}
			} catch (IOException | InvalidFormatException e) {
				e.printStackTrace();
			}
			FileOutputStream os = new FileOutputStream(docPath);
			document.write(os);
			os.flush();
			os.close();
		} catch (Exception e) {
			e.printStackTrace();
		} finally {
			if (is != null) {
				is.close();
			}
		}
	}

	//创建一个表格插入到key标记的位置
	public static <T> void exportBg(List<TableData> wordTableDataList, XWPFDocument doc) {
		try {
			List<XWPFParagraph> paragraphList = doc.getParagraphs();
			if (paragraphList != null && paragraphList.size() > 0) {
				for (TableData wordTableData : wordTableDataList) {
					String key = wordTableData.getKey();
					if (wordTableData.getDataList() == null) {
						continue;
					}
					for (XWPFParagraph paragraph : paragraphList) {
						List<XWPFRun> runs = paragraph.getRuns();
						for (XWPFRun run : runs) {
							String text = run.getText(0);
							if (text != null) {
								text = text.trim();
								if (text.contains(key)) {
									run.setText(text.replace(key, ""), 0);
									XmlCursor cursor = paragraph.getCTP().newCursor();
									// 在指定游标位置插入表格
									XWPFTable table = doc.insertNewTbl(cursor);
									CTTblPr tablePr = table.getCTTbl().getTblPr();
									CTTblWidth width = tablePr.addNewTblW();
									width.setW(BigInteger.valueOf(9800));
									insertInfo(table, wordTableData.getHeadList(), wordTableData.getDataList());
									break;
								}
							}
						}
					}
				}
			}
		} catch (IllegalAccessException | IntrospectionException | InvocationTargetException e) {
			e.printStackTrace();
		}


	}

	/**
	 * 把信息插入表格
	 */
	private static <T> void insertInfo(XWPFTable table, List<String> head, List<T> data) throws IntrospectionException, InvocationTargetException, IllegalAccessException {
		// 获取第一行
		XWPFTableRow row = table.getRow(0);
		// 获取这个东西用来改表格宽度
		CTTblPr tblPr = table.getCTTbl().getTblPr();
		// 改变长度策略为自己调整，默认为auto
		tblPr.getTblW().setType(STTblWidth.DXA);
		// 设置表格宽度为7000
		tblPr.getTblW().setW(BigInteger.valueOf(10500));
		CTTc firstTc = row.getCell(0).getCTTc();
		handleCTTC(row, firstTc);
		// 根据头创建表格head
		for (int col = 1; col < head.size(); col++) { // 默认会创建一列，即从第2列开始
			CTTc tc = row.createCell().getCTTc();
			handleCTTC(row, tc);
		}
		// 循环给表格添加头信息
		for (int i = 0; i < head.size(); i++) {
			XWPFTableCell cell = row.getCell(i);
			cell.setText("");
			// 设置字体颜色为白色
			CTTc ctTc = cell.getCTTc();
			CTP ctp = ctTc.getPList().get(0);
			CTR ctr = ctp.addNewR();
			CTText text = ctr.addNewT();
			text.setStringValue(head.get(i));
			CTRPr cellRPr = ctr.addNewRPr();
			CTColor color = cellRPr.addNewColor();
			color.setVal("FFFFFF"); // 设置字体颜色为白色
			// 设置表格标题行的背景颜色
			CTShd cellShading = row.getCell(i).getCTTc().addNewTcPr().addNewShd();
			cellShading.setFill("558DD4"); // 设置背景颜色为对应模板中的第一行title行颜色，可以根据需求修改颜色值
		}
		// 计数器
		int i = 0;
		int rowIndex = 0;
		// 循环填充body列表（列表为vo数组）
		for (T item : data) {
			// 获取类
			Class<?> clazz = item.getClass();
			// 获取item字段
			Field[] fields = item.getClass().getDeclaredFields();
			// 创建行
			row = table.createRow();
			// 修改行高为500
			row.getCtRow().addNewTrPr().addNewTrHeight().setVal(BigInteger.valueOf(500));
			// 设置交替行的背景颜色
			if (rowIndex % 2 == 0) {
				for (XWPFTableCell cell : row.getTableCells()) {
					CTTc ctTc = cell.getCTTc();
					CTShd cellShading = ctTc.addNewTcPr().addNewShd();
					cellShading.setFill("FFFFFF"); // 设置为白色背景
				}
			} else {
				for (XWPFTableCell cell : row.getTableCells()) {
					CTTc ctTc = cell.getCTTc();
					CTShd cellShading = ctTc.addNewTcPr().addNewShd();
					cellShading.setFill("F3F8FF"); // 设置背景颜色为对应模板中的颜色
				}
			}
			rowIndex ++;
			// 循环获取vo类的属性
			for (Field field : fields) {
				// 获取当前field的属性描述器
				BeanInfo beanInfo = Introspector.getBeanInfo(clazz);
				PropertyDescriptor[] descriptors = beanInfo.getPropertyDescriptors();
				// 或者查找特定属性
				PropertyDescriptor descriptor = null;
				for (PropertyDescriptor pd : descriptors) {
					if (pd.getName().equals(field.getName())) {
						descriptor = pd;
					}
				}
				// 获取field字段的get方法
				Method readMethod = descriptor.getReadMethod();
				// 执行get方法并填充到表格中
				row.getCell(i).setText(String.valueOf(readMethod.invoke(item)));
				// 计数器+1
				CTP ctp = row.getCell(i).getCTTc().getPList().get(0);
				CTPPr ctppr = ctp.addNewPPr();
				CTJc cellAlignment = ctppr.addNewJc();
				cellAlignment.setVal(STJc.CENTER);
				i++;
			}
			// 执行完一行计数器归零
			i = 0;
		}
	}

	private static void handleCTTC(XWPFTableRow row, CTTc tc) {
		// 第一行创建了多少列，后续增加的行自动增加列
		CTTcPr cPr = tc.addNewTcPr();
		//设置单元格高度为500
		row.getCtRow().addNewTrPr().addNewTrHeight().setVal(BigInteger.valueOf(500));
//			row.getCtRow().addNewTrPr().addNewTrHeight().setVal(BigInteger.valueOf(width));
		//可以用来设置单元格长度
		CTTblWidth width = cPr.addNewTcW();
		width.setW(BigInteger.valueOf(10050));
		CTP ctp = tc.getPList().get(0);
		CTPPr ctppr = ctp.addNewPPr();
		CTJc cellAlignment = ctppr.addNewJc();
		cellAlignment.setVal(STJc.CENTER);
	}

	/**
	 * 替换模板中的文本-doc
	 *
	 * @param doc
	 * @param textReplace
	 */
//	public static void replaceTextToWord(XWPFDocument doc ,Map<String,String> textReplace){
//		try{
//			for (IBodyElement bodyElement : doc.getBodyElements()) {
//				if (bodyElement instanceof XWPFParagraph) {
//					XWPFParagraph paragraph = (XWPFParagraph) bodyElement;
//					replaceTextInParagraph(paragraph, searchText, replacementText);
//				} else if (bodyElement instanceof XWPFTable) {
//					XWPFTable table = (XWPFTable) bodyElement;
//					for (XWPFTableRow row : table.getRows()) {
//						for (XWPFTableCell cell : row.getTableCells()) {
//							for (XWPFParagraph paragraph : cell.getParagraphs()) {
//								replaceTextInParagraph(paragraph, searchText, replacementText);
//							}
//						}
//					}
//				}
//			}
//		} catch (Exception e){
//			e.printStackTrace();
//		}
//	}
	public static void replaceTextToWord(XWPFDocument doc, Map<String, Object> textReplace) {
		try {
			for (XWPFParagraph paragraph : doc.getParagraphs()) {
				String text = paragraph.getText();
				if (text == null || text.equals("")) {
					continue;
				}
				// 处理字体不加粗
				boolean find = false ;
				for (String key : textReplace.keySet()) {
					if(text.contains(key)) {
                        find = true ;
                    }
					text = text.replace(key, textReplace.get(key).toString());
				}
				if(!find){
					continue;
				}
				List<XWPFRun> runs = paragraph.getRuns();
				int i = 0;
				for (XWPFRun run : runs) {
					if (i == 0) {
						run.setText(text, 0);
					} else {
						run.setText("", 0);
					}
					i++;
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public static void addCaseData(XWPFDocument doc, List<CaseData> delayCaseDataList, String key,String type,ImageConfigData alarmConfig,ImageConfigData alarmFlowConfig) {
		//准备list
		for (XWPFParagraph paragraph : doc.getParagraphs()) {
			String text = paragraph.getText();
			if(text != null && text.contains(key)){
				List<XWPFRun> runs = paragraph.getRuns();
				for (int i = 0; i < runs.size(); i++) {
					paragraph.removeRun(i);
					i--; // 调整索引以继续检查下一个运行
				}
				for (CaseData caseData : delayCaseDataList) {
					ImageConfigData config = alarmConfig;
					if(caseData.getType() == 1){
						config = alarmFlowConfig;
					}
					try {
						XWPFRun run = paragraph.createRun();
						run.setText(caseData.getTopDesc());
						run.addBreak();
						run = paragraph.createRun();
						run.setText(caseData.getDesc());
						run.addBreak();
						run = paragraph.createRun();
						run.setText(caseData.getLastDesc());
						run.addBreak();
						run = paragraph.createRun();
						InputStream imageStream = new FileInputStream(caseData.getImgPath());
						run.addPicture(imageStream, Document.PICTURE_TYPE_JPEG, "delay"+"_"+caseData.getOrder(), Units.toEMU(config.getWidth()), Units.toEMU(config.getHeight()));
						run.addBreak();
					} catch (Exception e){
						e.printStackTrace();
					}

				}
			}
		}
	}
}
