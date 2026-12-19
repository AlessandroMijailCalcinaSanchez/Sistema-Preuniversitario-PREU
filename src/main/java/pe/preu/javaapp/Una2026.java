package pe.preu.javaapp;

import java.io.*;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Catálogo de cantidades y ponderaciones UNA Puno 2026 tomado de la especificación institucional. */
public final class Una2026 {
    public record Course(String name,int capacity,BigDecimal factor) {}
    public record Slot(int number,String course,BigDecimal factor) {}
    private static final Map<String,List<Course>> CATALOG=load();
    private Una2026() {}
    private static Map<String,List<Course>> load(){
        var m=new LinkedHashMap<String,List<Course>>();
        for(String area:List.of("Ingenierías","Biomédicas","Sociales"))m.put(area,new ArrayList<>());
        try(var in=Una2026.class.getResourceAsStream("/una2026-courses.csv")){
            if(in==null)throw new IllegalStateException("Falta catálogo UNA 2026");
            try(var reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
                String row;boolean header=true;
                while((row=reader.readLine())!=null){if(header){header=false;continue;}if(row.isBlank())continue;
                    String[] fields=row.split(";",-1);if(fields.length!=7)throw new IllegalStateException("Fila de ponderaciones inválida");
                    for(int i=0;i<3;i++)m.get(List.of("Ingenierías","Biomédicas","Sociales").get(i)).add(new Course(fields[0],Integer.parseInt(fields[1+i*2]),new BigDecimal(fields[2+i*2])));
                }
            }
        }catch(IOException e){throw new IllegalStateException(e);}
        for(var entry:m.entrySet()){
            int total=entry.getValue().stream().mapToInt(Course::capacity).sum();
            BigDecimal score=BigDecimal.ZERO;
            for(var c:entry.getValue())score=score.add(c.factor.multiply(BigDecimal.valueOf(c.capacity*10L)));
            if(total!=60||score.compareTo(new BigDecimal("3000.000"))!=0)
                throw new IllegalStateException("Catálogo inválido para "+entry.getKey()+": preguntas="+total+" máximo="+score);
        }
        return Collections.unmodifiableMap(m);
    }
    public static List<Course> courses(String area){
        var result=CATALOG.get(area);if(result==null)throw new IllegalArgumentException("Área UNA no válida: "+area);return List.copyOf(result);
    }
    public static List<Slot> allocate(String area,int count){
        if(count<1||count>60)throw new IllegalArgumentException("Examen UNA: 1 a 60 preguntas");
        var courses=courses(area);
        int[] amounts=new int[courses.size()];double[] remainder=new double[courses.size()];int used=0;
        for(int i=0;i<courses.size();i++){
            double desired=(double)courses.get(i).capacity()*count/60.0;
            amounts[i]=(int)Math.floor(desired);remainder[i]=desired-amounts[i];used+=amounts[i];
        }
        List<Integer> indices=new ArrayList<>();for(int i=0;i<courses.size();i++)indices.add(i);
        indices.sort(Comparator.<Integer>comparingDouble(i->remainder[i]).reversed().thenComparingInt(i->i));
        for(int i=0;i<count-used;i++)amounts[indices.get(i)]++;
        var slots=new ArrayList<Slot>();int number=1;
        for(int i=0;i<courses.size();i++)for(int n=0;n<amounts[i];n++)slots.add(new Slot(number++,courses.get(i).name,courses.get(i).factor));
        if(slots.size()!=count)throw new IllegalStateException("Error de distribución proporcional");
        return slots;
    }
    public static BigDecimal maximum(List<Slot> slots){
        BigDecimal r=BigDecimal.ZERO;for(Slot slot:slots)r=r.add(slot.factor.multiply(BigDecimal.TEN));return r;
    }
}
