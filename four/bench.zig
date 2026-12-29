const std = @import("std");
fn nest() u64 {
    var acc:u64=0;
    for (0..2000000) |i| {
        const w=31+i%477;
        const h=23+i%359;
        const a=2443/w;
        const b=2443/h;
        var best:u64=0;
        for (0..1223/h+1) |r| best=@max(best,r*a+((1223-r*h)/w)*b);
        acc+=best;
    }
    return acc;
}
fn meter() u64 {
    var total:u64=0;
    var idle:u64=0;
    var peak:u64=0;
    var at:u64=0;
    var last:u64=0;
    var gaps:u64=0;
    for (0..40000000) |i| {
        const t=(i+i/97)*900;
        const wh=(i*37+i/11)%997;
        if(i>0) gaps+=(t-last)/900-1;
        last=t;
        if(wh>peak){peak=wh; at=t;}
        if(i%7==0) idle+=wh;
        total+=wh;
    }
    return total+idle+peak+at+gaps;
}
fn replay() u64 {
    var score:u64=0;
    for(0..1000000) |i| {
        var first:u64=64;
        var wrong:u64=0;
        for(0..64) |j| {
            const ref=(i*31+j*17)%65521;
            const cand=ref+@as(u64,@intFromBool((i*13+j*37)%101==0));
            if(ref!=cand){first=@min(first,j);wrong+=1;}
        }
        score+=first*65+wrong;
    }
    return score;
}
pub fn main() void {std.debug.print("{d}\n",.{CASE()});}
