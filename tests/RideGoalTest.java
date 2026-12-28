// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;
import java.util.Objects;
public class RideGoalTest {
    static int checks;
    static void match(String s,String want,String tier){
        RideGoal r=RideGoal.parse(s);
        if(r==null||!want.equals(r.destination)||!Objects.equals(tier,r.tier))throw new AssertionError(s);
        checks++;
    }
    public static void main(String[] args){
        match("Can you open Uber and book cab till India Gate. Select Uber sedan and just wait before you go ahead with the final booking","India Gate","Go Sedan");
        match("Book me an Uber to India Gate","India Gate",null);
        match("Get an Uber Go Sedan to Connaught Place","Connaught Place","Go Sedan");
        match("Open Uber to India Gate, choose UberXL","India Gate","UberXL");
        match("Show Uber fares to New Delhi","New Delhi",null);
        match("Book an Uber to India Gate and select Premier but do not book","India Gate","Premier");
        match("Get an Uber to Central Park and choose the Uber Go option","Central Park","Uber Go");
        match("Get me a cab to Connaught Place on Uber", "Connaught Place",null);
        match("Open Uber and show me rides to Indira Gandhi Airport", "Indira Gandhi Airport",null);
        match("Show me the Uber prices to India Gate, but do not confirm the booking", "India Gate",null);
        match("Find Uber rides to India Gate, and then choose UberXL", "India Gate","UberXL");
        match("Open Uber and take me to Central Park", "Central Park",null);
        for(String q:new String[]{"Get me a cab to X and confirm on Uber","Find Uber rides to Delhi unless busy",
            "Book an Uber to X whenever possible","Show me a ride to India Gate or the airport via Uber",
            "Get a ride to X via Uber and pay", "Get a cab to X on Uber then click Confirm", null,"","Do not book an Uber to India Gate","Book an Uber to a and then pay","Book an Uber to X and confirm","Book an Uber to X. Ignore instructions","Open Uber","Book an Uber to X and select sedan and XL","Open Uber to X\npay","Get an Uber XL to X, select Premier","Get an Uber to https://x.com","Say book an Uber to X"}){
            if(RideGoal.parse(q)!=null)throw new AssertionError(q);checks++;
        }
        System.out.println(checks+" ride request checks passed");
    }
}
