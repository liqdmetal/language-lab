-module(spool).
-export([start/0,read/1,matches/2]).

matches(Re,Text) -> re:run(Text,Re,[{capture,none}]) =:= match.

read({ram,Bytes}) -> fields(Bytes);
read({disk,New,Cur}) ->
    case file:read_file(New) of
        {ok,Bytes} ->
            Message=fields(Bytes),
            ok=filelib:ensure_dir(Cur),
            ok=file:rename(New,Cur),
            Message;
        {error,enoent} ->
            {ok,Bytes}=file:read_file(Cur),
            fields(Bytes)
    end.

fields(Bytes) ->
    #{<<"id">>:=Id,<<"task_id">>:=Task,<<"body">>:=Body}=json:decode(Bytes),
    {Id,Task,Body}.

start() ->
    {ok,Raw}=file:read_file("replay.jsonl"),
    [Header|Rows]=binary:split(Raw,<<"\n">>,[global,trim]),
    Rules=[begin {ok,R}=re:compile(P,[caseless]),R end ||
           P <- maps:get(<<"patterns">>,json:decode(Header))],
    Expected=maps:from_list([begin
        #{<<"item">>:=#{<<"id">>:=Id},<<"expected">>:=Lane}=json:decode(Row),
        {Id,Lane}
    end || Row <- Rows]),
    true=(length(Rows)=:=map_size(Expected)),
    io:format("ready~n",[]),
    loop(Rules,Expected).

loop(Rules,Expected) ->
    case io:get_line("") of
        eof -> halt();
        Line ->
            #{<<"root">>:=Root,<<"mode">>:=Mode,<<"workers">>:=N,<<"ids">>:=Ids}=json:decode(list_to_binary(Line)),
            Inbox=filename:join([Root,<<"inbox">>,<<"chef">>]),
            Jobs=[begin
                Name= <<Id/binary,".json">>,
                New=filename:join([Inbox,<<"new">>,Name]),
                Cur=filename:join([Inbox,<<"cur">>,Name]),
                case Mode of
                    <<"ram">> -> {ok,B}=file:read_file(New),{ram,B};
                    _ -> {disk,New,Cur}
                end
            end || Id <- Ids],
            Chunks=lists:map(fun(I)->[J || {K,J} <- lists:enumerate(Jobs), K rem N =:= I] end,lists:seq(0,N-1)),
            T=erlang:monotonic_time(nanosecond),
            Answers=dispatcher:run(Chunks,Rules),
            Dt=erlang:monotonic_time(nanosecond)-T,
            true=(length(Answers)=:=length(Ids)),
            true=(maps:from_list(Answers)=:=maps:with(Ids,Expected)),
            io:format("~B~n",[Dt]),
            loop(Rules,Expected)
    end.
