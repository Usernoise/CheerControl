package ru.cheerscroll.app;

import java.util.List;

public class JournalRowsTest {
    public static void main(String[] args){
        var rows=JournalRows.group("down\ndown\nup\ndown");
        var expected=List.of(new JournalRows.Row("down",2),new JournalRows.Row("up",1),new JournalRows.Row("down",1));
        if(!rows.equals(expected)||!JournalRows.group("").isEmpty())throw new AssertionError(rows);
        System.out.println("Journal rows passed");
    }
}
