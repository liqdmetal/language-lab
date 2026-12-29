-module(baseline).
-export([server/1,client/4]).

server({subject,_,Tag}=Inbox) ->
    receive
        {Tag,{ask,{subject,To,Ref},N}} ->
            To ! {Ref,N+1},
            server(Inbox);
        {Tag,stop} -> nil
    end.

client(_,_,0,Acc) -> Acc;
client({subject,Pid,Tag}=Inbox,{subject,_,Ref}=Reply,N,Acc) ->
    Pid ! {Tag,{ask,Reply,N}},
    receive
        {Ref,V} when V =:= N+1 -> client(Inbox,Reply,N-1,Acc+V)
    end.
