package com.touchless.studio.newappa2613e;
import static org.junit.Assert.*;
import org.junit.Test;
import java.io.*;
public class ListsTest {
    @Test public void mixedRules() throws Exception {
        String sample="0.0.0.0 A.example b.example # sample\na.example\n||ads.example^\n||bad.example^$script\nsite.example##div\nhttps://wrong.example/a\n127.0.0.1 localhost\n";
        ExtraLists.Data d=ExtraLists.parse(new BufferedReader(new StringReader(sample)));
        assertEquals(3,d.names.size());assertEquals(1,d.suffix.size());assertTrue(Rules.match(d.suffix,"a.ads.example"));
    }
    @Test public void rejectsEmpty(){try{ExtraLists.parse(new BufferedReader(new StringReader("<html>")));fail();}catch(IOException expected){}}
    @Test public void releaseNumber() throws Exception {assertEquals(12,AppUpdate.build("v1.0-b12"));}
    @Test public void httpsOnly(){try{ExtraLists.secure("http://example.com");fail();}catch(Exception expected){}}
}