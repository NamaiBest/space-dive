// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;
import java.util.*;

/** Names and order in the model list. */
public class ModelsTest {
    static int n;
    static void same(Object a,Object b){n++;if(!a.equals(b))throw new AssertionError(a+" is not "+b);}
    public static void main(String[] x){
        String[][] names={{"claude-opus-5-6","Claude Opus 5.6"},{"claude-haiku-4-5-20251001","Claude Haiku 4.5"},{"claude-3-5-sonnet-20241022","Claude 3.5 Sonnet"},{"claude-sonnet-5","Claude Sonnet 5"},
            {"gpt-5.5","GPT-5.5"},{"gpt-5.5-mini","GPT-5.5 Mini"},{"gpt-5-codex","GPT-5 Codex"},{"o4-mini","O4 Mini"},{"claude-3-opus-latest","Claude 3 Opus"}};
        for(String[] p:names)same(Models.pretty(p[0]),p[1]);
        List<Models.Item> all=new ArrayList<>();
        for(String id:new String[]{"claude-sonnet-5-6","claude-opus-5-6","claude-haiku-5-5","claude-sonnet-5-5","claude-opus-5-5","claude-other-1"})all.add(new Models.Item(id,null,Models.note(id)));
        StringBuilder b=new StringBuilder();for(Models.Item i:Models.claude(all))b.append(i.older?"-":"+").append(i.id.substring(7)).append(' ');
        same(b.toString(),"+opus-5-6 +sonnet-5-6 +haiku-5-5 -sonnet-5-5 -opus-5-5 -other-1 ");
        List<Models.Item> odd=Models.claude(new ArrayList<>(Collections.singletonList(new Models.Item("claude-other-1","",""))));same(odd.get(0).older,false);
        // Names come from a server, so they are cut and cleaned.
        same(new Models.Item("a","A\n\u202eB  C","null").name,"A B C");same(new Models.Item("a","x","null").note,"");
        same(new Models.Item("a",String.join("",Collections.nCopies(80,"m")),"").name.length(),48);
        same(new Models.Item("a","GPT-6.2-Sol","").name,"GPT-6.2 Sol");same(new Models.Item("a","GPT-6 Sol","").name,"GPT-6 Sol");
        same(new Models.Item("a","x","Previous generation model.").older,true);same(new Models.Item("a","x","Legacy fast model.").older,true);same(new Models.Item("a","x","Our most capable model.").older,false);
        for(String bad:new String[]{"","a b","a/b","\u202e",null})same(Models.valid(bad),false);
        System.out.println(n+" model name checks passed");
    }
}
