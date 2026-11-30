package com.example.smartdrop;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;

import androidx.core.content.ContextCompat;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.components.IMarker;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.utils.MPPointF;

import java.util.List;

/** Estilo compacto y uniforme para las gráficas de la app: pocas etiquetas, sin puntos y líneas suaves. */
final class GraficaUtil {

    private GraficaUtil() { }

    static void estilo(LineChart chart, Context context) {
        int texto = ContextCompat.getColor(context, R.color.ink_3);
        int rejilla = ContextCompat.getColor(context, R.color.line);
        chart.getDescription().setEnabled(false);
        chart.setDrawGridBackground(false);
        chart.setTouchEnabled(true);
        chart.setDragEnabled(true);
        chart.setScaleEnabled(false);
        chart.setPinchZoom(false);
        chart.setDoubleTapToZoomEnabled(false);
        chart.setExtraOffsets(4f, 4f, 8f, 6f);
        chart.setNoDataText("Aún no hay datos para este periodo");
        chart.setNoDataTextColor(texto);

        XAxis x = chart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setDrawGridLines(false);
        x.setGranularity(1f);
        x.setLabelCount(4);
        x.setAvoidFirstLastClipping(true);
        x.setTextColor(texto);
        x.setTextSize(10f);

        chart.getAxisRight().setEnabled(false);
        chart.getAxisLeft().setTextColor(texto);
        chart.getAxisLeft().setTextSize(10f);
        chart.getAxisLeft().setLabelCount(4, false);
        chart.getAxisLeft().setGridColor(rejilla);
        chart.getAxisLeft().setDrawAxisLine(false);

        Legend leyenda = chart.getLegend();
        leyenda.setTextColor(texto);
        leyenda.setTextSize(11f);
        leyenda.setForm(Legend.LegendForm.LINE);
        leyenda.setVerticalAlignment(Legend.LegendVerticalAlignment.BOTTOM);
        leyenda.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
        leyenda.setWordWrapEnabled(true);

        // Los puntos solo aparecen al tocar: un circulito con el valor encima (igual que en la web).
        chart.setMarker(new Marcador(context, chart));
        chart.setDrawMarkers(true);
    }

    /** Circulito en el dato tocado y una etiqueta con su valor. */
    private static final class Marcador implements IMarker {
        private final float densidad;
        private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borde = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fondoEtiqueta = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint texto = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final LineChart grafica;
        private String valor = "";

        Marcador(Context context, LineChart grafica) {
            this.grafica = grafica;
            densidad = context.getResources().getDisplayMetrics().density;
            borde.setColor(ContextCompat.getColor(context, R.color.surface));
            borde.setStyle(Paint.Style.STROKE);
            borde.setStrokeWidth(3 * densidad);
            fondoEtiqueta.setColor(ContextCompat.getColor(context, R.color.ink));
            texto.setColor(ContextCompat.getColor(context, R.color.surface));
            texto.setTextSize(12 * densidad);
            texto.setTextAlign(Paint.Align.CENTER);
            texto.setFakeBoldText(true);
        }

        @Override public MPPointF getOffset() { return MPPointF.getInstance(0, 0); }
        @Override public MPPointF getOffsetForDrawingAtPoint(float x, float y) { return getOffset(); }

        @Override
        public void refreshContent(Entry e, Highlight h) {
            float y = e.getY();
            valor = y == Math.round(y) ? String.valueOf(Math.round(y))
                    : String.format(java.util.Locale.getDefault(), "%.1f", y);
            // El circulito toma el color de la línea tocada.
            if (grafica.getData() != null && grafica.getData().getDataSetByIndex(h.getDataSetIndex()) != null) {
                relleno.setColor(grafica.getData().getDataSetByIndex(h.getDataSetIndex()).getColor());
            }
        }

        @Override
        public void draw(Canvas canvas, float x, float y) {
            float radio = 5 * densidad;
            canvas.drawCircle(x, y, radio, relleno);
            canvas.drawCircle(x, y, radio, borde);
            float ancho = texto.measureText(valor) + 16 * densidad;
            float alto = 24 * densidad;
            float arriba = y - radio - 8 * densidad - alto;
            if (arriba < 0) arriba = y + radio + 8 * densidad;
            float izq = Math.max(0, Math.min(x - ancho / 2, canvas.getWidth() - ancho));
            RectF caja = new RectF(izq, arriba, izq + ancho, arriba + alto);
            canvas.drawRoundRect(caja, 8 * densidad, 8 * densidad, fondoEtiqueta);
            canvas.drawText(valor, caja.centerX(), caja.centerY() - (texto.descent() + texto.ascent()) / 2, texto);
        }
    }

    static void etiquetas(LineChart chart, List<String> etiquetas) {
        chart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(etiquetas));
    }

    /** Línea principal: suave, sin puntos y con relleno degradado opcional. */
    static LineDataSet linea(List<Entry> datos, String nombre, int color, boolean relleno) {
        LineDataSet set = new LineDataSet(datos, nombre);
        set.setColor(color);
        set.setLineWidth(2.5f);
        set.setDrawCircles(false);
        set.setDrawValues(false);
        set.setMode(LineDataSet.Mode.HORIZONTAL_BEZIER);
        set.setHighLightColor(color);
        set.setDrawHorizontalHighlightIndicator(false);
        if (relleno) {
            set.setDrawFilled(true);
            GradientDrawable degradado = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{ (color & 0x00FFFFFF) | 0x55000000, (color & 0x00FFFFFF) | 0x05000000 });
            set.setFillDrawable(degradado);
        }
        return set;
    }

    /** Línea secundaria punteada (rangos mínimo/máximo esperados). */
    static LineDataSet lineaPunteada(List<Entry> datos, String nombre, int color) {
        LineDataSet set = linea(datos, nombre, color, false);
        set.setLineWidth(1.2f);
        set.enableDashedLine(10f, 8f, 0f);
        return set;
    }
}
