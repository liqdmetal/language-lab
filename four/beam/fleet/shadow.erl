-module(shadow).
-export([start/0]).

start() ->
    process_flag(trap_exit,false),
    #{<<"patterns">>:=Patterns}=json:decode(list_to_binary(io:get_line(""))),
    Rules=[begin {ok,R}=re:compile(P,[caseless]),R end || P <- Patterns],
    Rows=read([]),
    Jobs=[{ram,iolist_to_binary(json:encode(Item))} || {Item,_} <- Rows],
    Expected=lists:sort([{maps:get(<<"id">>,Item),E} || {Item,E} <- Rows]),
    N=min(4,max(1,length(Jobs))),
    Chunks=[[J || {K,J} <- lists:enumerate(Jobs), K rem N =:= I] || I <- lists:seq(0,N-1)],
    T=erlang:monotonic_time(nanosecond),
    Actual=dispatcher:run(Chunks,Rules),
    Ns=erlang:monotonic_time(nanosecond)-T,
    Count=length(Expected),
    Count=length(Actual),
    Mismatches=length([bad || {X,Y} <- lists:zip(Expected,lists:sort(Actual)), X=/=Y]),
    Fallback=length([ok || {_,I} <- Actual,I=:=length(Rules)]),
    io:format("~s~n",[json:encode(#{count=>Count, mismatches=>Mismatches,
                                   fallback=>Fallback,dispatch_ns=>Ns})]),
    halt().

read(Acc) ->
    case io:get_line("") of
        eof -> lists:reverse(Acc);
        Line ->
            #{<<"item">>:=Item,<<"expected">>:=E}=json:decode(list_to_binary(Line)),
            read([{Item,E}|Acc])
    end.
