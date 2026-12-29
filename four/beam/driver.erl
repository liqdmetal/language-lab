-module(driver).
-behaviour(supervisor).
-export([init/1,start_worker/2,main/0]).

subject() -> {subject,self(),make_ref()}.
now_ns() -> erlang:monotonic_time(nanosecond).
start_worker(Mod,Parent) ->
    Pid = spawn_link(fun() ->
        Inbox = subject(),
        Parent ! {ready,Inbox},
        Mod:server(Inbox)
    end),
    {ok,Pid}.
ready() ->
    receive {ready,Inbox} -> Inbox after 5000 -> error(no_worker) end.
init(Args) ->
    {ok,{#{strategy=>one_for_one,intensity=>10000,period=>60},
         [#{id=>worker,start=>{?MODULE,start_worker,Args}}]}}.

pair(Mod,Parent,N) ->
    {ok,Pid} = start_worker(Mod,self()),
    {subject,Pid,Tag}=Inbox=ready(),
    Reply=subject(),
    Parent ! waiting,
    receive go -> ok end,
    Sum=Mod:client(Inbox,Reply,N,0),
    true=(Sum =:= N*(N+3) div 2),
    Parent ! done,
    Pid ! {Tag,stop}.

wait(0,_) -> ok;
wait(N,Msg) -> receive Msg -> wait(N-1,Msg) after 15000 -> error(timeout) end.
batch(Mod,Pairs,N) ->
    Parent=self(),
    Ps=[spawn_link(fun()->pair(Mod,Parent,N) end) || _ <- lists:seq(1,Pairs)],
    wait(Pairs,waiting),
    T=now_ns(),
    [P ! go || P <- Ps],
    wait(Pairs,done),
    now_ns()-T.

restart(Mod) ->
    {ok,S}=supervisor:start_link(?MODULE,[Mod,self()]),
    Inbox=ready(),
    Reply=subject(),
    {message_queue_len,0}=process_info(self(),message_queue_len),
    {_,Times}=lists:foldl(fun(_,{Box,Acc}) ->
        {subject,Old,_}=Box,
        T=now_ns(),
        exit(Old,kill),
        {subject,New,_}=Next=ready(),
        true=(New=/=Old),
        2=Mod:client(Next,Reply,1,0),
        {Next,[now_ns()-T|Acc]}
    end,{Inbox,[]},lists:seq(1,200)),
    ok=gen_server:stop(S),
    lists:reverse(Times).

latency(Mod) ->
    {ok,Pid}=start_worker(Mod,self()),
    {subject,Pid,Tag}=Inbox=ready(),
    Reply=subject(),
    {message_queue_len,0}=process_info(self(),message_queue_len),
    Times=[begin T=now_ns(),2=Mod:client(Inbox,Reply,1,0),now_ns()-T end
           || _ <- lists:seq(1,5000)],
    Pid ! {Tag,stop},
    Times.

trial(Mod) ->
    #{single=>batch(Mod,1,100000),pairs64=>batch(Mod,64,4096),
      pairs1024=>batch(Mod,1024,256),latency=>latency(Mod),restart=>restart(Mod)}.
main() ->
    logger:set_primary_config(level,critical),
    process_flag(trap_exit,false),
    Mods=[actors,baseline],
    [trial(M) || M <- Mods],
    Rounds=[maps:from_list([{M,trial(M)} || M <- case I rem 2 of
        1 -> Mods; 0 -> lists:reverse(Mods) end]) || I <- lists:seq(1,8)],
    {message_queue_len,0}=process_info(self(),message_queue_len),
    Data=#{rounds=>Rounds,schedulers=>erlang:system_info(schedulers_online),
           jit=>erlang:system_info(emu_flavor),otp=>erlang:system_info(system_version)},
    ok=file:write_file("raw.json",json:encode(Data)),
    halt().
