package ru.university.jewelry.report;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.ColorScaleFormatting;
import org.apache.poi.ss.usermodel.ConditionalFormattingRule;
import org.apache.poi.ss.usermodel.ConditionalFormattingThreshold.RangeType;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.SheetConditionalFormatting;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.chart.AxisCrosses;
import org.apache.poi.xddf.usermodel.chart.AxisPosition;
import org.apache.poi.xddf.usermodel.chart.BarDirection;
import org.apache.poi.xddf.usermodel.chart.ChartTypes;
import org.apache.poi.xddf.usermodel.chart.XDDFBarChartData;
import org.apache.poi.xddf.usermodel.chart.XDDFCategoryAxis;
import org.apache.poi.xddf.usermodel.chart.XDDFChartData;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSource;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSourcesFactory;
import org.apache.poi.xddf.usermodel.chart.XDDFNumericalDataSource;
import org.apache.poi.xddf.usermodel.chart.XDDFValueAxis;
import org.apache.poi.xssf.usermodel.XSSFChart;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.SalesReportDTO;
import ru.university.jewelry.model.Order;
import ru.university.jewelry.model.OrderItem;

// отчёт по продажам в Excel (Apache POI), 4 листа:
//  «Сводка» - ключевые показатели
//  «По металлам» - таблица + столбчатая диаграмма выручки
//  «Тепловая карта» - выручка по категориям и месяцам с цветовой шкалой (белый -> золотой -> тёмный)
//  «Заказы» - список проданных заказов с автофильтром
@Slf4j
@Component
public class SalesExcelExporter {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM.yyyy");

    public byte[] export(SalesReportDTO report, List<Order> orders) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Styles styles = new Styles(workbook);
            summarySheet(workbook, styles, report);
            metalSheet(workbook, styles, report);
            heatMapSheet(workbook, styles, orders);
            ordersSheet(workbook, styles, orders);
            workbook.write(out);
            log.info("Сформирован Excel-отчёт: {} заказов, {} байт", orders.size(), out.size());
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось сформировать Excel-отчёт", e);
        }
    }

    private void summarySheet(XSSFWorkbook workbook, Styles styles, SalesReportDTO report) {
        Sheet sheet = workbook.createSheet("Сводка");
        Row title = sheet.createRow(0);
        cell(title, 0, "Отчёт по продажам ювелирного магазина", styles.title);
        Row period = sheet.createRow(1);
        cell(period, 0, "Период: " + (report.from() == null ? "с начала" : report.from()) + " - "
                + (report.to() == null ? LocalDate.now() : report.to()), null);

        Row header = sheet.createRow(3);
        cell(header, 0, "Показатель", styles.header);
        cell(header, 1, "Значение", styles.header);
        row(sheet, 4, "Количество заказов", report.ordersCount(), styles.integer);
        row(sheet, 5, "Выручка, руб.", report.revenue(), styles.money);
        row(sheet, 6, "Средний чек, руб.", report.averageCheck(), styles.money);
        sheet.setColumnWidth(0, 28 * 256);
        sheet.setColumnWidth(1, 18 * 256);
    }

    private void metalSheet(XSSFWorkbook workbook, Styles styles, SalesReportDTO report) {
        XSSFSheet sheet = workbook.createSheet("По металлам");
        Row header = sheet.createRow(0);
        cell(header, 0, "Металл", styles.header);
        cell(header, 1, "Выручка, руб.", styles.header);
        cell(header, 2, "Продано, г", styles.header);

        int rowIndex = 1;
        for (Map.Entry<?, BigDecimal> entry : report.revenueByMetal().entrySet()) {
            Row row = sheet.createRow(rowIndex++);
            cell(row, 0, String.valueOf(entry.getKey()), styles.text);
            number(row, 1, entry.getValue(), styles.money);
            number(row, 2, report.weightSoldByMetal().getOrDefault(entry.getKey(), BigDecimal.ZERO), styles.money);
        }
        sheet.setColumnWidth(0, 16 * 256);
        sheet.setColumnWidth(1, 16 * 256);
        sheet.setColumnWidth(2, 14 * 256);

        int last = rowIndex - 1;
        if (last < 1) {
            cell(sheet.createRow(1), 0, "Продаж за период нет", null);
            return;
        }
        // столбчатая диаграмма выручки по металлам
        XSSFDrawing drawing = sheet.createDrawingPatriarch();
        XSSFClientAnchor anchor = drawing.createAnchor(0, 0, 0, 0, 4, 1, 13, 20);
        XSSFChart chart = drawing.createChart(anchor);
        chart.setTitleText("Выручка по металлам, руб.");
        chart.setTitleOverlay(false);
        XDDFCategoryAxis bottom = chart.createCategoryAxis(AxisPosition.BOTTOM);
        XDDFValueAxis left = chart.createValueAxis(AxisPosition.LEFT);
        left.setCrosses(AxisCrosses.AUTO_ZERO);
        XDDFDataSource<String> metals = XDDFDataSourcesFactory.fromStringCellRange(sheet,
                new CellRangeAddress(1, last, 0, 0));
        XDDFNumericalDataSource<Double> revenue = XDDFDataSourcesFactory.fromNumericCellRange(sheet,
                new CellRangeAddress(1, last, 1, 1));
        XDDFChartData data = chart.createData(ChartTypes.BAR, bottom, left);
        XDDFChartData.Series series = data.addSeries(metals, revenue);
        series.setTitle("Выручка", null);
        ((XDDFBarChartData) data).setBarDirection(BarDirection.COL);
        chart.plot(data);
    }

    private void heatMapSheet(XSSFWorkbook workbook, Styles styles, List<Order> orders) {
        XSSFSheet sheet = workbook.createSheet("Тепловая карта");
        // категория -> месяц -> выручка
        Map<String, Map<YearMonth, BigDecimal>> matrix = new TreeMap<>();
        TreeSet<YearMonth> months = new TreeSet<>();
        for (Order order : orders) {
            YearMonth month = YearMonth.from(order.getCreatedAt());
            months.add(month);
            for (OrderItem item : order.getItems()) {
                String category = item.getJewelry().getCategory().getName();
                BigDecimal sum = item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity()));
                matrix.computeIfAbsent(category, c -> new TreeMap<>()).merge(month, sum, BigDecimal::add);
            }
        }
        cell(sheet.createRow(0), 0, "Выручка по категориям и месяцам, руб. (чем темнее - тем больше продаж)",
                styles.title);
        if (months.isEmpty()) {
            cell(sheet.createRow(2), 0, "Продаж за период нет", null);
            return;
        }
        List<YearMonth> monthList = new ArrayList<>(months);
        Row header = sheet.createRow(2);
        cell(header, 0, "Категория", styles.header);
        for (int i = 0; i < monthList.size(); i++) {
            cell(header, i + 1, monthList.get(i).format(MONTH), styles.header);
            sheet.setColumnWidth(i + 1, 13 * 256);
        }
        int rowIndex = 3;
        for (Map.Entry<String, Map<YearMonth, BigDecimal>> entry : matrix.entrySet()) {
            Row row = sheet.createRow(rowIndex++);
            cell(row, 0, entry.getKey(), styles.text);
            for (int i = 0; i < monthList.size(); i++) {
                number(row, i + 1, entry.getValue().getOrDefault(monthList.get(i), BigDecimal.ZERO), styles.money);
            }
        }
        sheet.setColumnWidth(0, 22 * 256);

        // трёхцветная шкала: минимум - белый, медиана - золотой, максимум - тёмно-коричневый
        SheetConditionalFormatting formatting = sheet.getSheetConditionalFormatting();
        ConditionalFormattingRule rule = formatting.createConditionalFormattingColorScaleRule();
        ColorScaleFormatting scale = rule.getColorScaleFormatting();
        scale.getThresholds()[0].setRangeType(RangeType.MIN);
        scale.getThresholds()[1].setRangeType(RangeType.PERCENTILE);
        scale.getThresholds()[1].setValue(50d);
        scale.getThresholds()[2].setRangeType(RangeType.MAX);
        ((XSSFColor) scale.getColors()[0]).setARGBHex("FFFFFFFF");
        ((XSSFColor) scale.getColors()[1]).setARGBHex("FFE2C27A");
        ((XSSFColor) scale.getColors()[2]).setARGBHex("FF8F6D2F");
        formatting.addConditionalFormatting(
                new CellRangeAddress[] { new CellRangeAddress(3, rowIndex - 1, 1, monthList.size()) }, rule);
    }

    private void ordersSheet(XSSFWorkbook workbook, Styles styles, List<Order> orders) {
        Sheet sheet = workbook.createSheet("Заказы");
        String[] columns = { "Номер", "Дата", "Покупатель", "Статус", "Позиций", "Сумма, руб." };
        Row header = sheet.createRow(0);
        for (int i = 0; i < columns.length; i++) {
            cell(header, i, columns[i], styles.header);
        }
        int rowIndex = 1;
        for (Order order : orders.stream().sorted(Comparator.comparing(Order::getCreatedAt)).toList()) {
            Row row = sheet.createRow(rowIndex++);
            number(row, 0, BigDecimal.valueOf(order.getId()), styles.integer);
            cell(row, 1, order.getCreatedAt().format(DATE_TIME), styles.text);
            cell(row, 2, order.getUser().getFullName() != null ? order.getUser().getFullName()
                    : order.getUser().getUsername(), styles.text);
            cell(row, 3, order.getStatus().name(), styles.text);
            number(row, 4, BigDecimal.valueOf(order.getItems().stream().mapToInt(OrderItem::getQuantity).sum()),
                    styles.integer);
            number(row, 5, order.getTotalAmount(), styles.money);
        }
        int[] widths = { 10, 18, 28, 14, 10, 16 };
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
        }
        sheet.createFreezePane(0, 1);
        if (rowIndex > 1) {
            sheet.setAutoFilter(new CellRangeAddress(0, rowIndex - 1, 0, columns.length - 1));
        }
    }

    private void row(Sheet sheet, int index, String name, Object value, CellStyle style) {
        Row row = sheet.createRow(index);
        cell(row, 0, name, null);
        number(row, 1, value instanceof BigDecimal b ? b : BigDecimal.valueOf(((Number) value).longValue()), style);
    }

    private void cell(Row row, int column, String value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value);
        if (style != null) {
            cell.setCellStyle(style);
        }
    }

    private void number(Row row, int column, BigDecimal value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value.doubleValue());
        cell.setCellStyle(style);
    }

    private static class Styles {
        final CellStyle title;
        final CellStyle header;
        final CellStyle text;
        final CellStyle money;
        final CellStyle integer;

        Styles(XSSFWorkbook workbook) {
            Font bold = workbook.createFont();
            bold.setBold(true);
            Font big = workbook.createFont();
            big.setBold(true);
            big.setFontHeightInPoints((short) 14);

            title = workbook.createCellStyle();
            title.setFont(big);

            header = bordered(workbook);
            header.setFont(bold);
            header.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            text = bordered(workbook);
            money = bordered(workbook);
            money.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            integer = bordered(workbook);
            integer.setDataFormat(workbook.createDataFormat().getFormat("0"));
        }

        private static CellStyle bordered(XSSFWorkbook workbook) {
            CellStyle style = workbook.createCellStyle();
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
            return style;
        }
    }
}
