package pe.preu.javaapp;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Map;
import java.util.Objects;
import java.util.Locale;
import javax.imageio.ImageIO;

/** Salida para pantalla e impresión. El QR se inserta sin reescalar y conserva el margen blanco. */
final class IdentityCard {
    private static final Color INK=new Color(0x211944), MUTED=new Color(0x5B6179),
        WHITE=Color.WHITE, GOLD=new Color(0xFFCA4B);
    private final BufferedImage canvas=new BufferedImage(1350,852,BufferedImage.TYPE_INT_RGB);
    private final Graphics2D g=canvas.createGraphics();
    private final Map<String,Object> data;
    private IdentityCard(Map<String,Object> data){this.data=data;}
    private String value(String key){return Objects.toString(data.get(key),"").strip();}
    private void text(String content,int x,int y,int max,int size,Color color,boolean bold){
        int style=bold?Font.BOLD:Font.PLAIN;
        String str=content.replaceAll("\\s+"," ");
        g.setFont(new Font(Font.SANS_SERIF,style,size));
        while(g.getFontMetrics().stringWidth(str)>max&&size>21)
            g.setFont(new Font(Font.SANS_SERIF,style,--size));
        if(g.getFontMetrics().stringWidth(str)>max){
            while(str.length()>1&&g.getFontMetrics().stringWidth(str+"…")>max)str=str.substring(0,str.length()-1);
            str+="…";
        }
        g.setColor(color);g.drawString(str,x,y);
    }
    private void rect(Color c,int x,int y,int w,int h,int r){
        g.setColor(c);g.fillRoundRect(x,y,w,h,r,r);
    }
    private void portrait(BufferedImage photo,Color accent){
        int x=53,y=251,w=274,h=349;
        Shape crop=new RoundRectangle2D.Double(x,y,w,h,36,36);g.setClip(crop);
        if(photo!=null){
            double scale=Math.max((double)w/photo.getWidth(),(double)h/photo.getHeight());
            int sw=(int)Math.ceil(photo.getWidth()*scale),sh=(int)Math.ceil(photo.getHeight()*scale);
            g.drawImage(photo,x+(w-sw)/2,y+(h-sh)/3,sw,sh,null);
        }else{
            g.setPaint(new GradientPaint(x,y,accent,x+w,y+h,INK));g.fill(crop);
            g.setColor(new Color(255,255,255,20));g.fillOval(x+50,y+195,300,300);
            String[] parts=value("name").toUpperCase(Locale.ROOT).split("\\s+");
            String initials=parts[0].substring(0,1)+(parts.length>1?parts[parts.length/2].substring(0,1):"");
            g.setColor(WHITE);g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,104));
            g.drawString(initials,x+(w-g.getFontMetrics().stringWidth(initials))/2,y+209);
        }
        g.setClip(null);
    }
    private void drawName(){
        String full=value("name");String left=full,right="";
        if(full.length()>15){
            int split=-1;
            for(int i=1;i<full.length();i++)if(full.charAt(i)==' '&&(split<0||Math.abs(i-full.length()/2)<Math.abs(split-full.length()/2)))split=i;
            if(split>0){left=full.substring(0,split);right=full.substring(split+1);}
        }
        text(left,366,right.isEmpty()?353:318,481,50,INK,true);
        if(!right.isEmpty())text(right,366,379,481,50,INK,true);
    }
    private void paint(BufferedImage photo,BufferedImage qr) throws IOException {
        String role=value("role");
        boolean student=role.equals(AccessRules.ESTUDIANTE),teacher=role.equals(AccessRules.DOCENTE);
        Color accent=student?new Color(0x5130A5):teacher?new Color(0x00685F):new Color(0x16509A);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        rect(WHITE,0,0,1350,852,0);
        g.setPaint(new GradientPaint(0,0,INK,1350,100,accent));g.fillRect(0,0,1350,190);
        g.setClip(0,0,1350,190);g.setColor(new Color(255,255,255,24));g.setStroke(new BasicStroke(4));
        for(int n=0;n<9;n++)g.drawOval(674+n*18,-321+n*18,680-n*36,680-n*36);
        g.setClip(null);
        rect(GOLD,0,190,1350,9,0);
        try(InputStream stream=IdentityCard.class.getResourceAsStream("/static/logo.png")){
            if(stream!=null){
                g.setClip(new RoundRectangle2D.Double(48,26,188,136,26,26));
                g.drawImage(ImageIO.read(stream),48,26,188,136,null);g.setClip(null);
            }
        }
        text("Academia Preuniversitaria",271,85,645,43,WHITE,true);
        text("PreU   /   Carné institucional",272,136,637,35,new Color(0xE7E1FF),false);
        rect(WHITE,949,58,351,77,76);
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,36));g.setColor(accent);
        g.drawString(role,1125-g.getFontMetrics().stringWidth(role)/2,110);
        portrait(photo,accent);
        drawName();
        rect(new Color(0xE2E4ED),366,418,469,3,0);
        text(student?"PROGRAMA":teacher?"ÁREA DOCENTE":"FUNCIÓN",367,473,465,24,MUTED,true);
        String mode=value("modality"),grade=value("grade_snapshot");
        String title=student?(mode.isEmpty()?"Sin ciclo activo":mode+(grade.isEmpty()||(!mode.equals("Primaria")&&!mode.equals("Secundaria"))?"":" · "+grade+".º")):
            teacher?(value("courses").isEmpty()?"Plana docente":value("courses")):"Apoyo académico";
        text(title,366,522,482,38,accent,true);
        String detail=student?(value("room").isEmpty()?"Consulta en Secretaría":"Salón "+value("room")+" · "+value("shift")):teacher?"Enseñanza y evaluación":"Asistencia y seguimiento";
        text(detail,367,577,473,30,MUTED,false);
        rect(new Color(0xF0F2F8),53,637,795,77,22);
        text("CÓDIGO",79,685,120,25,MUTED,true);text(value("code"),226,688,588,35,INK,true);
        rect(new Color(0xDCE0EB),878,226,436,436,26);
        rect(WHITE,881,229,430,430,22);
        g.drawImage(qr,1096-qr.getWidth()/2,444-qr.getHeight()/2,null);
        text(student?"QR de asistencia":"QR de identificación",917,709,389,31,accent,true);
        rect(INK,0,764,1350,88,0);rect(GOLD,52,791,9,35,4);
        text("SEDE "+value("site"),85,820,382,32,WHITE,true);
        String until=value("end_date");
        String note=!student?"Uso personal e intransferible":until.isEmpty()?"Vigencia sujeta a matrícula":"Fin del ciclo  ·  "+java.time.LocalDate.parse(until).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,32));g.setColor(WHITE);g.drawString(note,1295-g.getFontMetrics().stringWidth(note),819);
    }
    static byte[] render(Map<String,Object> data,byte[] photo,byte[] qr) throws IOException{
        var card=new IdentityCard(data);
        try{
            BufferedImage portrait=null;
            if(photo!=null)try(var image=ImageIO.createImageInputStream(new ByteArrayInputStream(photo))){
                var readers=ImageIO.getImageReaders(image);
                if(readers.hasNext()){
                    var reader=readers.next();
                    try{
                        reader.setInput(image,true,true);
                        if((long)reader.getWidth(0)*reader.getHeight(0)<=24000000L)portrait=reader.read(0);
                    }finally{reader.dispose();}
                }
            }catch(IOException ignored){}
            card.paint(portrait,ImageIO.read(new ByteArrayInputStream(qr)));
            var out=new ByteArrayOutputStream();ImageIO.write(card.canvas,"PNG",out);return out.toByteArray();
        }finally{card.g.dispose();}
    }
}
