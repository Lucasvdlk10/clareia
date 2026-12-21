package br.com.marketingcore.clareia

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date

/** A4 simples, sem rede ou conteúdo ativo. Toda entrada variável vira texto hexadecimal. */
object LocalStatement {
    private val locale=Locale.forLanguageTag("pt-BR")
    private fun encoded(value:String):String {
        val bytes=value.replace(Regex("""\s+""")," ").toByteArray(charset("windows-1252"))
        val hex="0123456789ABCDEF"
        return buildString{for(b in bytes){val v=b.toInt() and 255;append(hex[v shr 4]);append(hex[v and 15])}}
    }
    fun write(output:OutputStream, period:String, rows:List<StatementRecord>){
        val totals=StatementRules.summarize(rows)
        val pages=StatementRules.pages(rows)
        val out=ByteArrayOutputStream()
        val offsets=mutableListOf<Int>()
        val date=SimpleDateFormat("dd/MM/yyyy",locale)
        fun line(s:String){out.write((s+"\n").toByteArray(Charsets.US_ASCII))}
        fun obj(body:String){offsets.add(out.size());line("${offsets.size} 0 obj\n$body\nendobj")}
        line("%PDF-1.4")
        obj("<< /Type /Catalog /Pages 2 0 R >>")
        val kids=pages.indices.joinToString(" "){"${5+it*2} 0 R"}
        obj("<< /Type /Pages /Count ${pages.size} /Kids [$kids] >>")
        obj("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>")
        obj("<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>")
        pages.forEachIndexed{i,page->
            val content=buildString{
                fun text(x:Int,y:Int,s:String,size:Int=10,font:String="F2"){
                    append("BT /$font $size Tf $x $y Td <${encoded(s)}> Tj ET\n")
                }
                append("0.12 0.25 0.17 rg\n")
                text(34,794,"Clareia  /  Extrato local",20,"F1");text(34,765,period,14,"F1")
                text(34,741,"Entradas: ${FinanceRules.formatBrl(totals.incomeCents)}     Saídas: ${FinanceRules.formatBrl(totals.expenseCents)}")
                text(34,720,"Resultado: ${FinanceRules.formatBrl(totals.netCents)}",12,"F1")
                text(34,684,"Data",11,"F1");text(112,684,"Descrição e categoria",11,"F1");text(429,684,"Valor",11,"F1")
                append("0.28 0.41 0.28 RG 34 676 m 560 676 l S\n")
                if(page.isEmpty())text(34,650,"Nenhuma movimentação registrada.")
                page.forEachIndexed{j,row->
                    val y=657-j*17
                    text(34,y,date.format(Date(row.timestamp)))
                    text(112,y,"${row.description.take(31)} / ${row.category.take(13)}")
                    val sign=if(row.kind=="INCOME")"+" else "-"
                    text(429,y,sign+" "+FinanceRules.formatBrl(row.amountCents))
                }
                text(34,39,"Somente registros locais. Não substitui extrato bancário.",9)
                text(474,39,"${i+1} / ${pages.size}",9)
            }
            obj("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents ${6+i*2} 0 R >>")
            obj("<< /Length ${content.length} >>\nstream\n${content}endstream")
        }
        val start=out.size();val count=offsets.size+1
        line("xref\n0 $count\n0000000000 65535 f ")
        offsets.forEach{line("${it.toString().padStart(10,'0')} 00000 n ")}
        line("trailer\n<< /Size $count /Root 1 0 R >>\nstartxref\n$start\n%%EOF")
        out.writeTo(output)
    }
}
