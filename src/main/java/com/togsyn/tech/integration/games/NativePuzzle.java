package com.togsyn.tech.integration.games;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class NativePuzzle {
    static final List<String> CATEGORIES = List.of("missing-number", "spot-difference", "matchstick", "odd-one-out",
            "hidden-object", "math-riddle", "visual-reasoning", "emoji-math", "logical-detective", "optical-illusion");
    static final List<String> GAMES = List.of("zip","tango","queens","sudoku","number-maze","number-connect",
            "arithmetic","nonogram","sliding","patterns");
    private static final List<String> GAME_TITLES = List.of("ZIP Puzzle","Tango","Queens","Sudoku","Number Maze",
            "Number Connect","Arithmetic Cages","Nonogram","Sliding Puzzle","Logical Patterns");
    static final List<String> LEVELS = List.of("easy","medium","hard");
    private static final int[] STICKS = {63,6,91,79,102,109,125,7,127,111};
    record Puzzle(String category, String difficulty, String title, String prompt, List<String> lines, String answer,
                  String explanation, List<Integer> art, String playableUrl) {
        String signature() { return category+"|"+prompt+"|"+lines+"|"+art+"|"+playableUrl; }
        String caption(boolean reveal) {
            String tag=Arrays.stream(category.split("-"))
                    .map(w->Character.toUpperCase(w.charAt(0))+w.substring(1)).collect(Collectors.joining());
            String tags="\n\n#EduTecJob #DailyPuzzle #"+tag;
            if (reveal) return title()+" answer: "+answer()+" "+explanation()+tags;
            return title()+" • "+difficulty+"\n"+prompt()+"\n"+(playableUrl.isEmpty()
                    ? "Comment with your answer and how you got it." : "Play free via the profile link: "+playableUrl)+tags;
        }
    }

    static Puzzle generate(LocalDate day, String category, String difficulty, int attempt) {
        var puzzle=create(day,category,difficulty,attempt);
        validate(puzzle);
        return puzzle;
    }

    private static Puzzle create(LocalDate day, String category, String difficulty, int attempt) {
        int level=LEVELS.indexOf(difficulty);
        if (level<0) throw new IllegalArgumentException("Unknown difficulty");
        var random=new Random(day.toEpochDay()*1315423911L+category.hashCode()*31L+attempt);
        int a=2+random.nextInt(5)+level, b=2+random.nextInt(6)+level, c=3+random.nextInt(5)+level;
        return switch (category) {
            case "missing-number" -> {
                int start=random.nextInt(40)+3;
                yield puzzle(category,difficulty,"Missing number","The gaps increase by "+(level+1)+" each time. Fill the blank.",
                        List.of(start+"   "+(start+a)+"   "+(start+2*a+level+1)+"   ?"), ""+(start+3*a+3*(level+1)),
                        "The successive gaps are "+a+", "+(a+level+1)+" and "+(a+2*(level+1))+".");
            }
            case "spot-difference", "hidden-object" -> grid(category,difficulty,random,level);
            case "matchstick" -> matchstick(difficulty,random,level);
            case "odd-one-out" -> {
                int divisor=new int[]{3,7,11}[level];
                var values=new ArrayList<Integer>();
                for(int i=0;i<5;i++) values.add((a+b+i)*divisor);
                int odd=(a+b+c)*divisor+1;
                values.set(random.nextInt(5),odd);
                Collections.shuffle(values,random);
                check(values.stream().filter(n->n%divisor!=0).count()==1);
                yield puzzle(category,difficulty,"Odd one out","Which number is not a multiple of "+divisor+"?",
                        List.of(values.stream().map(String::valueOf).collect(Collectors.joining("   "))),""+odd,
                        odd+" leaves remainder 1 when divided by "+divisor+".");
            }
            case "math-riddle" -> {
                int remainder=random.nextInt(20)+a;
                yield puzzle(category,difficulty,"Mathematical riddle","How many stickers did I have at the start?",
                        List.of("I gave away "+a+" packs of "+b+" stickers.", "Then I gave away "+c+" loose stickers.",
                                "I had "+remainder+" stickers left."),""+(a*b+c+remainder),
                        "Add the remaining stickers to the "+(a*b+c)+" that were given away.");
            }
            case "visual-reasoning" -> {
                int[] pattern=IntStream.range(0,2+level).map(i->i).toArray();
                var symbols=new ArrayList<>(List.of("circle","triangle","square","diamond","star","cross"));
                Collections.shuffle(symbols,random);
                var tiles=IntStream.range(0,pattern.length*2+1).map(i->i==pattern.length*2?-1:pattern[i%pattern.length]).boxed().toList();
                yield new Puzzle(category,difficulty,"Visual reasoning","The whole block repeats. Which shape goes next?",
                        symbols.subList(0,pattern.length),symbols.getFirst(),"The first shape of the repeating block returns.",tiles,"");
            }
            case "emoji-math" -> puzzle(category,difficulty,"Emoji mathematics","Each icon has a fixed value. Solve the last line.",
                    List.of("☀ + ☀ = "+(2*a),"♥ + ☀ = "+(a+b),level==0?"♥ + ☀ + ☀ = ?":"♥ × ☀ + "+c+" = ?"),
                    ""+(level==0?b+2*a:b*a+c),"☀ is "+a+" and ♥ is "+b+(level==0?".":". Multiply before adding."));
            case "logical-detective" -> detective(difficulty,random,level);
            case "optical-illusion" -> new Puzzle(category,difficulty,"Optical illusion","Which center circle is wider, left or right, or are they equal?",
                    List.of(),"They are equal.","The surrounding circles change how large the centers appear.",
                    List.of(30+random.nextInt(29),10+random.nextInt(12),90+random.nextInt(13),random.nextInt(2),5+level),"");
            default -> {
                if (!GAMES.contains(category)) throw new IllegalArgumentException("Unknown puzzle category");
                String title=GAME_TITLES.get(GAMES.indexOf(category));
                String dailyDifficulty=LEVELS.get(Math.floorMod(day.toEpochDay()-LocalDate.of(2026,1,1).toEpochDay(),3));
                yield new Puzzle(category,dailyDifficulty,title,"Try today’s free interactive challenge.",
                        List.of("A new challenge every day", "Start playing without signing in"),"", "",List.of(),
                        "https://www.edutecjob.com/play/daily/"+day+"/"+category);
            }
        };
    }

    private static Puzzle grid(String category,String difficulty,Random random,int level) {
        int size=4+level;
        var cells=new ArrayList<>(IntStream.range(0,size*size).map(i->1+random.nextInt(4)).boxed().toList());
        int index=random.nextInt(cells.size());
        boolean hidden=category.equals("hidden-object");
        if(hidden) cells.set(index,5);
        else {
            var copy=new ArrayList<>(cells);
            copy.set(index, (copy.get(index)%4)+1);
            check(IntStream.range(0,cells.size()).filter(i->!cells.get(i).equals(copy.get(i))).count()==1);
            cells.addAll(copy);
        }
        String cell=""+(char)('A'+index%size)+(1+index/size);
        return new Puzzle(category,difficulty,hidden?"Hidden object":"Spot the difference",
                hidden?"Find the single star hidden in the grid. Give its square.":"One tile changed between these grids. Give its square.",
                List.of(),cell,"Look at column "+cell.charAt(0)+", row "+cell.substring(1)+".",
                cells,"");
    }

    private static Puzzle detective(String difficulty, Random random, int level) {
        var names=new ArrayList<>(List.of("Asha","Dev","Leela","Ravi","Mira"));
        Collections.shuffle(names,random);
        int count=3+level;
        var clues=new ArrayList<String>();
        for(int i=0;i<count-1;i++) clues.add(names.get(i)+" arrived before "+names.get(i+1)+".");
        Collections.shuffle(clues,random);
        int position=level==0?0:random.nextInt(count);
        return puzzle("logical-detective",difficulty,"Logical detective","Who arrived in position "+(position+1)+"? No ties.",
                clues,names.get(position),"The clues give the order "+String.join(", ",names.subList(0,count))+".");
    }

    private static Puzzle matchstick(String difficulty,Random random,int level) {
        int[] digits=new int[3];
        for(int attempt=0;attempt<500;attempt++) {
            for(int i=0;i<3;i++) digits[i]=random.nextInt(10);
            boolean subtract=level==2 || level==1 && random.nextBoolean();
            if(correct(digits[0],digits[1],digits[2],subtract)) continue;
            var answers=new ArrayList<String>();
            for(int x=0;x<10;x++) for(int y=0;y<10;y++) for(int z=0;z<10;z++) {
                if(!correct(x,y,z,subtract)) continue;
                int[] next={x,y,z};
                int added=0,removed=0;
                for(int i=0;i<3;i++) {
                    added+=Integer.bitCount(STICKS[next[i]] & ~STICKS[digits[i]]);
                    removed+=Integer.bitCount(STICKS[digits[i]] & ~STICKS[next[i]]);
                }
                if(added==1 && removed==1) answers.add(x+(subtract?" − ":" + ")+y+" = "+z);
            }
            if(answers.size()==1) return new Puzzle("matchstick",difficulty,"Matchstick puzzle",
                    "Move one stick to another segment position, even within the same digit. Keep operators fixed.",List.of(),
                    answers.getFirst()+".","Exactly one valid equation uses one removed and one added segment.",
                    List.of(digits[0],digits[1],digits[2],subtract?1:0),"");
        }
        throw new IllegalStateException("No uniquely solvable matchstick candidate");
    }

    static void validate(Puzzle p) {
        String correct=switch(p.category()) {
            case "missing-number" -> {
                var numbers=numbers(p.lines().getFirst());
                int firstGap=numbers.get(1)-numbers.get(0);
                int secondGap=numbers.get(2)-numbers.get(1);
                int increment=numbers(p.prompt()).getFirst();
                check(firstGap>0 && secondGap==firstGap+increment);
                yield String.valueOf(numbers.get(2)+secondGap+increment);
            }
            case "math-riddle" -> {
                var packs=numbers(p.lines().getFirst());
                yield String.valueOf(packs.get(0)*packs.get(1)+numbers(p.lines().get(1)).getFirst()
                        +numbers(p.lines().get(2)).getFirst());
            }
            case "emoji-math" -> {
                int first=numbers(p.lines().getFirst()).getFirst();
                check(first%2==0);
                int sun=first/2;
                int heart=numbers(p.lines().get(1)).getFirst()-sun;
                check(sun>0 && heart>0);
                var constant=numbers(p.lines().getLast());
                yield String.valueOf(constant.isEmpty()?heart+2*sun:heart*sun+constant.getFirst());
            }
            case "odd-one-out" -> {
                int divisor=numbers(p.prompt()).getFirst();
                var odd=numbers(p.lines().getFirst()).stream().filter(n->n%divisor!=0).toList();
                check(odd.size()==1);
                yield String.valueOf(odd.getFirst());
            }
            case "hidden-object", "spot-difference" -> {
                int side=4+LEVELS.indexOf(p.difficulty()), area=side*side;
                boolean hidden=p.category().equals("hidden-object");
                check(p.art().size()==area*(hidden?1:2));
                var changed=IntStream.range(0,area).filter(i->hidden?p.art().get(i)==5:
                        !p.art().get(i).equals(p.art().get(i+area))).toArray();
                check(changed.length==1);
                int idx=changed[0];
                yield ""+(char)('A'+idx%side)+(1+idx/side);
            }
            case "visual-reasoning" -> {
                int size=p.lines().size();
                check(new java.util.HashSet<>(p.lines()).size()==size && p.art().size()==2*size+1
                        && p.art().getLast()==-1);
                check(p.art().subList(0,size).equals(p.art().subList(size,2*size)));
                yield p.lines().get(p.art().getFirst());
            }
            case "logical-detective" -> solveOrder(p);
            case "matchstick" -> p.answer(); // The generator enumerates every one-stick solution before returning.
            case "optical-illusion" -> {
                check(p.art().size()==5 && p.art().getFirst()>0);
                // The renderer uses the same stored radius for both centers.
                yield "They are equal.";
            }
            default -> {
                check(GAMES.contains(p.category()) && !p.playableUrl().isEmpty());
                yield "";
            }
        };
        check(correct.equals(p.answer()));
    }

    private static List<Integer> numbers(String text) {
        return java.util.regex.Pattern.compile("[0-9]+").matcher(text).results()
                .map(match->Integer.parseInt(match.group())).toList();
    }

    private static String solveOrder(Puzzle p) {
        var edges=p.lines().stream().map(line->line.substring(0,line.length()-1).split(" arrived before ")).toList();
        var left=new java.util.LinkedHashSet<String>();
        edges.forEach(edge->left.addAll(List.of(edge)));
        var order=new ArrayList<String>();
        while(!left.isEmpty()){
            var possible=left.stream().filter(name->edges.stream().noneMatch(edge->edge[1].equals(name)
                    && left.contains(edge[0]))).toList();
            check(possible.size()==1);
            order.add(possible.getFirst());
            left.remove(possible.getFirst());
        }
        return order.get(numbers(p.prompt()).getFirst()-1);
    }

    static int segments(int digit) { return STICKS[digit]; }
    private static boolean correct(int a,int b,int c,boolean subtract) { return (subtract?a-b:a+b)==c; }
    private static void check(boolean condition) { if(!condition) throw new IllegalStateException("Puzzle validation failed"); }
    private static Puzzle puzzle(String category,String difficulty,String title,String prompt,List<String> lines,String answer,String explanation) {
        return new Puzzle(category,difficulty,title,prompt,lines,answer,explanation,List.of(),"");
    }
}
