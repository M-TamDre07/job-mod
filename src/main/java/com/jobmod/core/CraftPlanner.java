package com.jobmod.core;

import java.util.*;
import java.util.function.Predicate;

/** Menyusun urutan kumpulkan -> lebur -> rakit dari resep dan isi ransel. Java murni. */
public final class CraftPlanner {
    public record Recipe(String output, int count, List<List<String>> slots, boolean table, boolean smelt) {}
    public enum Kind { GATHER, CRAFT, SMELT }
    public record Step(Kind kind, String item, int amount, Recipe recipe) {}
    public record Plan(List<Step> steps, boolean needsTable, boolean needsFurnace) {
        public int gatherUnits() { return steps.stream().filter(s -> s.kind() == Kind.GATHER).mapToInt(Step::amount).sum(); }
    }
    private static final int MAX_DEPTH = 8;
    private final Map<String, List<Recipe>> recipes;
    private final Predicate<String> gatherable;
    public CraftPlanner(Map<String, List<Recipe>> recipes, Predicate<String> gatherable) {
        this.recipes = recipes; this.gatherable = gatherable;
    }
    private static final class State {
        final Map<String, Integer> stock;
        final List<Step> steps;
        boolean table, furnace;
        int fuel;
        State(Map<String, Integer> stock) { this.stock = new HashMap<>(stock); this.steps = new ArrayList<>(); }
        State(State o) { stock = new HashMap<>(o.stock); steps = new ArrayList<>(o.steps); table=o.table; furnace=o.furnace; fuel=o.fuel; }
    }
    public Optional<Plan> plan(String item, int amount, Map<String,Integer> inventory, boolean tableNearby, boolean furnaceNearby) {
        State start = new State(inventory);
        start.stock.remove(item);
        start.table = tableNearby || inventory.getOrDefault("crafting_table",0)>0;
        start.furnace = furnaceNearby || inventory.getOrDefault("furnace",0)>0;
        State done = produce(start,item,amount,new HashSet<>(),0);
        if (done == null) return Optional.empty();
        boolean table = done.steps.stream().anyMatch(x -> x.recipe()!=null && x.recipe().table());
        boolean furnace = done.steps.stream().anyMatch(x -> x.kind()==Kind.SMELT);
        return Optional.of(new Plan(done.steps,table,furnace));
    }
    private State need(State s, String item, int amount, Set<String> visiting, int depth) {
        int have=s.stock.getOrDefault(item,0), used=Math.min(have,amount);
        s.stock.put(item,have-used);
        if(used==amount) return s;
        int missing=amount-used;
        if(gatherable.test(item)) { s.steps.add(new Step(Kind.GATHER,item,missing,null)); return s; }
        State made=produce(s,item,missing,visiting,depth);
        if(made!=null) made.stock.merge(item,-missing,Integer::sum);
        return made;
    }
    private State produce(State from,String item,int amount,Set<String> visiting,int depth) {
        if(depth>MAX_DEPTH || !visiting.add(item)) return null;
        State best=null;
        for(Recipe r:recipes.getOrDefault(item,List.of())) {
            State s=new State(from);
            int times=(amount+r.count()-1)/r.count();
            if(r.table()&&!s.table) { s.table=true; s=need(s,"crafting_table",1,visiting,depth+1); }
            if(s!=null&&r.smelt()&&!s.furnace) { s.furnace=true; s=need(s,"furnace",1,visiting,depth+1); }
            Map<List<String>,Integer> totals=new LinkedHashMap<>();
            for(List<String> slot:r.slots()) totals.merge(slot,times,Integer::sum);
            for(var e:totals.entrySet()) { if(s==null) break; s=ingredient(s,e.getKey(),e.getValue(),visiting,depth+1); }
            if(s!=null&&r.smelt()&&s.fuel<times) {
                int coal=(times-s.fuel+7)/8; s=need(s,"coal",coal,visiting,depth+1);
                if(s!=null) s.fuel+=coal*8;
            }
            if(s==null) continue;
            if(r.smelt()) s.fuel-=times;
            s.steps.add(new Step(r.smelt()?Kind.SMELT:Kind.CRAFT,item,times,r));
            s.stock.merge(item,times*r.count(),Integer::sum);
            if(best==null||units(s)<units(best)) best=s;
        }
        visiting.remove(item);
        return best;
    }
    private static int units(State s) { return s.steps.stream().filter(x->x.kind()==Kind.GATHER).mapToInt(Step::amount).sum(); }
    private State ingredient(State from,List<String> options,int amount,Set<String> visiting,int depth) {
        State s=new State(from); int left=amount;
        for(String option:options) {
            int take=Math.min(left,s.stock.getOrDefault(option,0));
            if(take>0) { s.stock.merge(option,-take,Integer::sum); left-=take; }
        }
        if(left==0) return s;
        State best=null; int tried=0;
        List<String> ordered=new ArrayList<>(options);
        ordered.sort(Comparator.comparingInt(o -> owned(from,o)?0:1));
        for(String option:ordered) {
            State attempt=need(new State(s),option,left,new HashSet<>(visiting),depth);
            if(attempt!=null&&(best==null||units(attempt)<units(best))) best=attempt;
            if(best!=null&&(units(best)==units(from)||++tried>=3)) break;
        }
        return best;
    }
    private boolean owned(State s,String item) {
        for(Recipe r:recipes.getOrDefault(item,List.of()))
            for(List<String> slot:r.slots()) if(slot.stream().anyMatch(i->s.stock.getOrDefault(i,0)>0)) return true;
        return false;
    }
}