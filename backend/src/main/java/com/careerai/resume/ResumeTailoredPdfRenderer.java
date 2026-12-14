package com.careerai.resume;

import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.pdfbox.pdmodel.graphics.color.PDColor;
import org.apache.pdfbox.pdmodel.graphics.color.PDDeviceRGB;
import java.io.ByteArrayOutputStream;
import java.util.*;

import org.springframework.stereotype.Component;

/** Compact two-page-friendly A4 renderer matching the uploaded resume's navy, single-column style. */
@Component
public class ResumeTailoredPdfRenderer {
    private static final float LEFT=42, RIGHT=42, TOP=38, BOTTOM=38;
    private static final PDColor NAVY=new PDColor(new float[]{0.12f,0.22f,0.37f}, PDDeviceRGB.INSTANCE);
    private static final Set<String> HEADINGS=Set.of("PROFESSIONAL SUMMARY","SUMMARY","TECHNICAL SKILLS","SKILLS","WORK EXPERIENCE","EXPERIENCE","PROJECTS","EDUCATION","CERTIFICATIONS & AWARDS","CERTIFICATIONS","AWARDS");

    public byte[] render(String resumeText) {
        try (PDDocument doc=new PDDocument(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            PDType1Font regular=new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font bold=new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            Page page=new Page(doc,regular,bold);
            String[] lines=resumeText.replace("\r\n","\n").replace('\r','\n').split("\n");
            boolean nameWritten=false;
            for(String raw:lines) {
                String line=clean(raw).trim();
                if(line.isEmpty()) { page.y-=2.5f; continue; }
                if(!nameWritten) {
                    page.center(line,bold,17,NAVY);
                    nameWritten=true;
                    continue;
                }
                if(isHeading(line)) { page.section(line); continue; }
                if(line.startsWith("•") || line.startsWith("·") || line.startsWith("-") || line.startsWith("*")) {
                    page.paragraph("- "+line.replaceFirst("^[•·*\\-]\\s*",""),regular,8.1f,10.0f,12);
                } else if(line.matches("(?i).{1,100}\\s[|–-]\\s.{1,120}") && line.length()<180) {
                    page.paragraph(line,bold,8.3f,10.5f,0);
                } else {
                    page.paragraph(line,regular,8.2f,10.2f,0);
                }
            }
            page.close();
            doc.save(out);
            return out.toByteArray();
        } catch(Exception ex) {
            throw new IllegalStateException("Could not create the tailored resume PDF",ex);
        }
    }
    private static String clean(String s) {
        return s.replace('•','-').replace('–','-').replace('—','-').replace('’','\'').replace('“','"').replace('”','"')
            .replaceAll("[^\\x20-\\x7E]"," ");
    }
    private static boolean isHeading(String line) {
        return HEADINGS.contains(line.replaceAll("[:：]$","").toUpperCase(Locale.ROOT));
    }
    private static final class Page {
        final PDDocument doc; final PDType1Font regular,bold;
        PDPage page; PDPageContentStream stream; float y;
        Page(PDDocument d,PDType1Font r,PDType1Font b)throws Exception{doc=d;regular=r;bold=b;next();}
        void next()throws Exception{if(stream!=null)stream.close();page=new PDPage(PDRectangle.A4);doc.addPage(page);stream=new PDPageContentStream(doc,page);y=page.getMediaBox().getHeight()-TOP;}
        void ensure(float height)throws Exception{if(y-height<BOTTOM)next();}
        void center(String text,PDFont font,float size,PDColor color)throws Exception{
            float w=font.getStringWidth(text)*size/1000f;
            stream.beginText();stream.setFont(font,size);stream.setNonStrokingColor(color);stream.newLineAtOffset(Math.max(LEFT,(page.getMediaBox().getWidth()-w)/2),y);stream.showText(text);stream.endText();y-=22;
        }
        void section(String text)throws Exception{
            ensure(20); y-=3;
            stream.beginText();stream.setFont(bold,9.6f);stream.setNonStrokingColor(NAVY);stream.newLineAtOffset(LEFT,y);stream.showText(text.toUpperCase(Locale.ROOT));stream.endText();
            y-=4;stream.setStrokingColor(NAVY);stream.setLineWidth(.55f);stream.moveTo(LEFT,y);stream.lineTo(page.getMediaBox().getWidth()-RIGHT,y);stream.stroke();y-=10;
        }
        void paragraph(String text,PDFont font,float size,float leading,float indent)throws Exception{
            String remaining=text;
            while(!remaining.isBlank()){
                List<String> words=Arrays.asList(remaining.trim().split("\\s+"));
                StringBuilder line=new StringBuilder();int consumed=0;
                for(String word:words){
                    String candidate=line.isEmpty()?word:line+" "+word;
                    if(font.getStringWidth(candidate)*size/1000f>page.getMediaBox().getWidth()-LEFT-RIGHT-indent)break;
                    line.setLength(0);line.append(candidate);consumed++;
                }
                if(line.isEmpty()){line.append(words.get(0));consumed=1;}
                ensure(leading);
                stream.beginText();stream.setFont(font,size);stream.setNonStrokingColor(java.awt.Color.BLACK);stream.newLineAtOffset(LEFT+indent,y);stream.showText(line.toString());stream.endText();
                y-=leading;
                remaining=String.join(" ",words.subList(consumed,words.size()));
            }
        }
        void close()throws Exception{if(stream!=null)stream.close();}
    }
}
