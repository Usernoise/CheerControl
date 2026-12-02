package ru.cheerscroll.app;

import java.util.ArrayList;
import java.util.List;

final class JournalRows {
    record Row(String text,int count) {}
    static List<Row> group(String entries){
        List<Row> rows=new ArrayList<>();
        if(entries.isEmpty())return rows;
        String[] lines=entries.split("\n");
        for(int i=0;i<lines.length;){
            int next=i+1;
            while(next<lines.length && lines[next].equals(lines[i]))next++;
            rows.add(new Row(lines[i],next-i));
            i=next;
        }
        return rows;
    }
}
