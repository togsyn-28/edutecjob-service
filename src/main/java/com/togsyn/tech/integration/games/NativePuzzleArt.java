package com.togsyn.tech.integration.games;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

final class NativePuzzleArt {
    private static final Color INK=new Color(0x142544), PAPER=new Color(0xFFF9EB);
    private static final BufferedImage LOGO=logo();
    private static final int[] COLORS={0x007D75,0x3849A1,0x982A50,0x855511,0x5E3C95};
    private static final String[] GLYPHS={"","●","▲","■","◆","★","✚"};
    private static final String[] SHAPES={"circle","triangle","square","diamond","star","cross"};

    byte[] image(NativePuzzle.Puzzle p, int height, boolean reveal) throws IOException {
        var frame=new BufferedImage(1080,height,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=frame.createGraphics();
        Color accent=new Color(COLORS[Math.floorMod(p.category().hashCode(),COLORS.length)]);
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(accent); g.fillRect(0,0,1080,height);
            int top=height==1350?80:250;
            int bottom=height==1350?80:250;
            g.setColor(PAPER); g.fillRoundRect(42,top,996,height-top-bottom,54,54);
            if(LOGO!=null) g.drawImage(LOGO,380,top+42,48,48,null);
            at(g,"EduTecJob",LOGO==null?540:564,top+82,40,accent,true);
            text(g,p.title(),top+165,63,INK,true);
            text(g,reveal?"ANSWER REVEAL":p.difficulty().toUpperCase(java.util.Locale.ROOT),top+222,30,accent,true);
            int y=top+295;
            if(reveal) {
                y=paragraph(g,p.answer(),y,61,accent,true)+60;
                paragraph(g,p.explanation(),y,41,INK,false);
            } else {
                y=paragraph(g,p.prompt(),y,43,INK,true)+45;
                switch(p.category()) {
                    case "spot-difference","hidden-object" -> grids(g,p,y,accent);
                    case "matchstick" -> sticks(g,p,y,accent);
                    case "optical-illusion" -> illusion(g,p,y,accent);
                    case "visual-reasoning" -> {
                        int step=850/p.art().size();
                        for(int i=0;i<p.art().size();i++){
                            int tile=p.art().get(i);
                            at(g,tile<0?"?":GLYPHS[java.util.Arrays.asList(SHAPES).indexOf(p.lines().get(tile))+1],
                                    115+i*step+step/2,y+75,65,accent,true);
                        }
                    }
                    default -> {
                        for(String line:p.lines()) y=paragraph(g,line,y,49,INK,false)+20;
                    }
                }
            }
            text(g,reveal?"Follow for tomorrow’s puzzle":p.playableUrl().isEmpty()?"Comment with your answer":"Play free via the link in bio",
                    height-bottom-105,37,accent,true);
            text(g,"edutecjob.com",height-bottom-52,28,INK,false);
        } finally { g.dispose(); }
        var bytes=new ByteArrayOutputStream();
        if(!ImageIO.write(frame,"jpeg",bytes)) throw new IOException("JPEG encoder unavailable");
        return bytes.toByteArray();
    }

    byte[] video(NativePuzzle.Puzzle puzzle, boolean reveal, String ffmpeg) throws IOException, InterruptedException {
        Path dir=Files.createTempDirectory("etj-puzzle-video-");
        try {
            Path still=dir.resolve("frame.jpg"), out=dir.resolve("output.mp4");
            Files.write(still,image(puzzle,1920,reveal));
            var encoder=new ProcessBuilder(ffmpeg,"-hide_banner","-loglevel","error","-nostdin","-filter_threads","1",
                    "-loop","1","-framerate","24","-i",still.toString(),"-t","8","-vf",
                    "scale=in_range=full:out_range=limited,format=yuv420p,fade=t=in:st=0:d=0.4,fade=t=out:st=7.6:d=0.4","-an","-c:v","libx264","-threads","2",
                    "-preset","ultrafast","-pix_fmt","yuv420p","-color_range","tv","-movflags","+faststart",out.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            try {
                if(!encoder.waitFor(60,TimeUnit.SECONDS) || encoder.exitValue()!=0)
                    throw new IOException("Reel encoder failed or timed out");
            } finally { if(encoder.isAlive()) encoder.destroyForcibly(); }
            if(Files.size(out)>32L*1024*1024) throw new IOException("Reel exceeds upload limit");
            return Files.readAllBytes(out);
        } finally {
            try(var paths=Files.list(dir)) {
                for(Path path:paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
            Files.deleteIfExists(dir);
        }
    }

    private static void grids(Graphics2D g,NativePuzzle.Puzzle p,int y,Color accent) {
        int side=4+NativePuzzle.LEVELS.indexOf(p.difficulty());
        int count=p.art().size()/(side*side), step=count==1?70:60;
        for(int group=0;group<count;group++){
            int x=count==1?(1080-side*step)/2: (group==0?105:605);
            for(int i=0;i<side;i++){
                at(g,""+(char)('A'+i),x+i*step+step/2,y,22,INK,true);
                at(g,""+(i+1),x-20,y+45+i*step,22,INK,true);
            }
            for(int i=0;i<side*side;i++){
                int left=x+i%side*step, top=y+10+i/side*step;
                g.setColor(new Color(0xEEE7D9)); g.fillRoundRect(left,top,step-4,step-4,10,10);
                int tile=p.art().get(group*side*side+i);
                at(g,GLYPHS[tile],left+step/2,top+step/2+12,36,accent,true);
            }
        }
    }

    private static void sticks(Graphics2D g,NativePuzzle.Puzzle p,int y,Color accent) {
        int[][] lines={{0,0,76,0},{76,0,76,75},{76,75,76,150},{0,150,76,150},
                {0,75,0,150},{0,0,0,75},{0,75,76,75}};
        g.setStroke(new BasicStroke(10,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(accent);
        for(int n=0;n<3;n++) {
            int x=242+n*260, mask=NativePuzzle.segments(p.art().get(n));
            for(int i=0;i<lines.length;i++) if((mask&(1<<i))!=0){
                int[] l=lines[i]; g.drawLine(x+l[0],y+l[1],x+l[2],y+l[3]);
            }
        }
        at(g,p.art().get(3)==1?"−":"+",410,y+96,66,INK,true);
        at(g,"=",670,y+96,66,INK,true);
    }

    private static void illusion(Graphics2D g,NativePuzzle.Puzzle p,int y,Color accent) {
        for(int group=0;group<2;group++) {
            int x=group==0?315:765, center=y+190;
            int radius=group==p.art().get(3)?p.art().get(1):p.art().get(2)/2;
            int n=p.art().get(4);
            g.setColor(new Color(0x8EADBC));
            for(int i=0;i<n;i++) {
                double angle=2*Math.PI*i/n;
                int px=x+(int)(124*Math.cos(angle)), py=center+(int)(124*Math.sin(angle));
                g.fillOval(px-radius,py-radius,radius*2,radius*2);
            }
            int r=p.art().getFirst();
            g.setColor(accent); g.fillOval(x-r,center-r,r*2,r*2);
            at(g,group==0?"LEFT":"RIGHT",x,center+203,26,INK,true);
        }
    }

    private static int paragraph(Graphics2D g,String value,int y,int size,Color color,boolean bold) {
        g.setFont(font(size,bold));
        var lines=new ArrayList<String>(); String line="";
        for(String word:value.split(" +")){
            String next=line.isEmpty()?word:line+" "+word;
            if(!line.isEmpty() && g.getFontMetrics().stringWidth(next)>874){lines.add(line);line=word;}
            else line=next;
        }
        lines.add(line);
        for(String item:lines){text(g,item,y,size,color,bold);y+=size+13;}
        return y;
    }

    private static BufferedImage logo() {
        try(var in=NativePuzzleArt.class.getResourceAsStream("/native-campaign-logo.png")) {
            return in==null?null:ImageIO.read(in);
        } catch(IOException e) { return null; }
    }

    private static Font font(int size,boolean bold){return new Font(Font.SANS_SERIF,bold?Font.BOLD:Font.PLAIN,size);}
    private static void text(Graphics2D g,String text,int y,int size,Color color,boolean bold){at(g,text,540,y,size,color,bold);}
    private static void at(Graphics2D g,String text,int x,int y,int size,Color color,boolean bold){
        g.setFont(font(size,bold)); g.setColor(color); g.drawString(text,x-g.getFontMetrics().stringWidth(text)/2,y);
    }
}
