<script lang="ts">
	import { HugeiconsIcon } from '@hugeicons/svelte';
	import {
		Alert02Icon,
		ArrowDown01Icon,
		FavouriteIcon,
		GoBackward15SecIcon,
		GoForward15SecIcon,
		Maximize01Icon,
		Minimize01Icon,
		MusicNote01Icon,
		NextIcon,
		PauseIcon,
		PlayIcon,
		PreviousIcon,
		RepeatIcon,
		RepeatOne01Icon,
		ShuffleIcon,
		VolumeHighIcon
	} from '@hugeicons/core-free-icons';
	import * as api from '$lib/api';
	import { Button } from '$lib/components/ui/button';
	import * as Popover from '$lib/components/ui/popover';
	import { lyricView } from '$lib/mobile.svelte';
	import {
		np,
		playback,
		cycleRepeat,
		seekPlayback,
		skipBy,
		SKIP_SECS,
		toggleNowPlayingRating
	} from '$lib/player.svelte';
	import { t } from '$lib/i18n.svelte';
	import { thumb } from '$lib/thumb';
	import SpeedPicker from './SpeedPicker.svelte';
	import ArtistLine from './ArtistLine.svelte';
	import TrackMenu from './TrackMenu.svelte';
	import QueueList from './QueueList.svelte';
	import LyricsView from './LyricsView.svelte';
	import CommentsView from './CommentsView.svelte';

	// Kept mounted while the player is closed (see +layout.svelte): the lyrics list keeps its
	// scroll position and does not refetch every time the sheet is minimised. `open` drives the
	// slide; the component is offscreen and inert when closed.
	let { open = true }: { open?: boolean } = $props();

	// A phone-shaped now-playing view, laid out like YouTube Music: large cover, title/artist and
	// actions, seek, transport, then the Up next / Lyrics / Comments sheet. The desktop component
	// is a two-column stage built around a container query; on a 360px screen that column is the
	// whole screen, so this keeps the same stores and the same QueueList/LyricsView/CommentsView.
	let seekDrag = $state<number | null>(null);
	let artFailed = $state(false);
	// Volume override: the phone player defaults to 100 so the hardware keys are the gain stage,
	// but a deliberate boost to 500 is available behind a warning for quiet recordings.
	let boost = $state(playback.volume > 100 ? playback.volume : 100);
	$effect(() => {
		boost = playback.volume > 100 ? playback.volume : 100;
	});
	function setBoost(v: number, persist = true) {
		const value = Math.max(100, Math.min(500, Math.round(v)));
		boost = value;
		playback.volume = value;
		api.setVolume(value).catch(() => {});
		if (persist) api.setSetting('volume', String(value)).catch(() => {});
	}
	function resetBoost() {
		setBoost(100);
	}
	// Once the cinematic view has been opened, keep it mounted and just slide it out. Destroying it
	// on every minimise threw away the lyrics scroll and refetched the lyric document on reopen.
	let cinematicMounted = $state(false);
	$effect(() => {
		if (lyricView.full) cinematicMounted = true;
		if (!open) lyricView.full = false;
		if (np.tab !== 'lyrics') lyricView.full = false;
	});
	const shown = $derived(seekDrag ?? playback.clock);
	$effect(() => {
		playback.now?.thumbnail; // a new track gets a fresh attempt at its artwork
		artFailed = false;
	});
	// The phone's own volume keys are the gain stage; keep the app at unity whenever the player is
	// shown, including after a cold start that restored a desktop-set mpv level.
	$effect(() => {
		if (!open || !playback.now) return;
		playback.volume = 100;
		api.setVolume(100).catch(() => {});
	});
	const currentSong = $derived.by(() => {
		const cur = playback.queue.items[playback.queue.currentIndex];
		return cur?.video_id === playback.now?.videoId ? cur : null;
	});
	const local = $derived(!!playback.now && api.isLocalId(playback.now.videoId));
	const shuffleOn = $derived(playback.queue.shuffle ?? false);
	const repeat = $derived(playback.queue.repeat ?? 'off');
	// A podcast episode swaps shuffle/repeat blanks for speed and ±15s skips (#500): the controls
	// a podcast listener reaches for, in the places the song controls sit.
	const episode = $derived(!!playback.now?.isEpisode);
	const sourceName = $derived(playback.queue.sourceName || t('player.now_playing'));
	const tabs = $derived(
		local
			? (['queue', 'lyrics'] as const)
			: (['queue', 'lyrics', 'comments'] as const),
	);

	const fmt = (secs: number) => {
		if (!secs || secs < 0) return '0:00';
		const s = Math.floor(secs);
		const h = Math.floor(s / 3600);
		const m = Math.floor((s % 3600) / 60);
		return `${h ? `${h}:` : ''}${h ? m.toString().padStart(2, '0') : m}:${(s % 60)
			.toString()
			.padStart(2, '0')}`;
	};

	function onSeekCommit(e: Event) {
		const v = Number((e.target as HTMLInputElement).value);
		seekPlayback(v);
		seekDrag = null;
	}
</script>

<div
	class="mobile-nowplaying fixed inset-0 z-30 flex flex-col bg-background {open
		? 'is-open'
		: 'is-closed'}"
	aria-hidden={!open}
	inert={!open}
	style="padding-top:max(1.75rem, env(safe-area-inset-top));padding-bottom:max(0.75rem, env(safe-area-inset-bottom))"
>
	<header class="flex h-12 shrink-0 items-center gap-1 px-2">
		<button
			type="button"
			onclick={() => (np.open = false)}
			class="flex size-10 items-center justify-center rounded-full text-muted-foreground transition-colors active:bg-muted"
			aria-label={t('player.minimize_player')}
		>
			<HugeiconsIcon icon={ArrowDown01Icon} class="h-6 w-6" />
		</button>
		<div class="min-w-0 flex-1 px-1 text-center">
			<p class="text-[10px] font-medium uppercase tracking-[0.16em] text-muted-foreground">
				{t('player.playing_from')}
			</p>
			<p class="truncate text-xs font-semibold">{sourceName}</p>
		</div>
		<Popover.Root>
			<Popover.Trigger
				class="relative flex size-10 shrink-0 items-center justify-center rounded-full text-muted-foreground transition-colors active:bg-muted {boost >
				100
					? 'text-primary'
					: ''}"
				aria-label="Volume boost"
				title="Volume boost"
			>
				<HugeiconsIcon icon={VolumeHighIcon} class="h-5 w-5" />
				{#if boost > 100}
					<HugeiconsIcon
						icon={Alert02Icon}
						class="absolute right-1 top-1 h-3.5 w-3.5 rounded-full bg-background text-primary"
					/>
				{/if}
			</Popover.Trigger>
			<Popover.Content side="bottom" align="end" sideOffset={8} class="w-72 p-4">
				<div class="flex items-start gap-2">
					<HugeiconsIcon icon={Alert02Icon} class="mt-0.5 h-4 w-4 shrink-0 text-primary" />
					<div class="min-w-0">
						<p class="text-sm font-semibold">Volume boost</p>
						<p class="mt-0.5 text-xs leading-snug text-muted-foreground">
							Up to 500% can distort the audio and damage your hearing or the phone speaker.
							Leave it at 100% and use the phone's volume keys unless a track is very quiet.
						</p>
					</div>
				</div>
				<div class="mt-3 flex items-center gap-3">
					<input
						type="range"
						class="range flex-1"
						style="--pct:{(boost - 100) / 4}%"
						min="100"
						max="500"
						step="5"
						value={boost}
						oninput={(e) => setBoost(Number((e.target as HTMLInputElement).value), false)}
						onchange={(e) => setBoost(Number((e.target as HTMLInputElement).value))}
						aria-label="Volume boost percent"
					/>
					<span class="min-w-[4ch] text-right text-sm font-semibold tabular-nums">{boost}%</span>
				</div>
				<button
					type="button"
					class="mt-3 w-full rounded-lg border px-3 py-2 text-xs font-medium text-muted-foreground transition-colors active:bg-muted"
					onclick={resetBoost}
				>
					Reset to 100%
				</button>
			</Popover.Content>
		</Popover.Root>
		{#if currentSong}
			<TrackMenu
				song={currentSong}
				linksOnly
				playlistId={playback.queue.sourceId}
				queueIndex={playback.queue.currentIndex}
				triggerClass="flex size-10 items-center justify-center rounded-full text-muted-foreground transition-colors active:bg-muted"
			/>
		{:else}
			<span class="size-10 shrink-0"></span>
		{/if}
	</header>

	<div class="flex min-h-0 flex-1 flex-col">
		<!-- Lyrics get the page: a full-size cover leaves only three lines on a phone. The other
		     tabs keep the artwork; the full-screen button opens the cinematic view. -->
		{#if np.tab === 'lyrics'}
			<div class="flex shrink-0 items-center gap-3 px-4 pb-1 pt-1">
				{#if playback.now?.thumbnail && !artFailed}
					<img
						src={thumb(playback.now.thumbnail, 120)}
						alt=""
						onerror={() => (artFailed = true)}
						class="h-12 w-12 shrink-0 rounded-xl object-cover shadow-sm"
					/>
				{:else}
					<div class="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-muted">
						<HugeiconsIcon icon={MusicNote01Icon} class="h-5 w-5 text-muted-foreground/40" />
					</div>
				{/if}
				<div class="min-w-0 flex-1">
					<p class="truncate text-sm font-semibold">{playback.now?.title ?? ''}</p>
					<p class="truncate text-xs text-muted-foreground">{playback.now?.artists ?? ''}</p>
				</div>
				<button
					type="button"
					onclick={() => {
						cinematicMounted = true;
						lyricView.full = true;
					}}
					class="flex size-10 shrink-0 items-center justify-center rounded-full text-muted-foreground transition-colors active:bg-muted"
					aria-label={t('player.enlarge_lyrics')}
				>
					<HugeiconsIcon icon={Maximize01Icon} class="h-5 w-5" />
				</button>
			</div>
			<div class="flex shrink-0 items-center gap-2 px-4 pb-1 text-[11px] text-muted-foreground">
				<span class="min-w-[4ch] text-right tabular-nums">{fmt(shown)}</span>
				<input
					type="range"
					class="range flex-1"
					style="--pct:{playback.duration ? (shown / playback.duration) * 100 : 0}%"
					min="0"
					max={playback.duration || 0}
					value={shown}
					oninput={(e) => (seekDrag = Number((e.target as HTMLInputElement).value))}
					onchange={onSeekCommit}
					aria-label={t('player.seek')}
				/>
				<span class="min-w-[4ch] tabular-nums">{fmt(playback.duration)}</span>
			</div>
		{:else}
			<div class="flex shrink-0 flex-col px-5 pt-1">
				<button
					type="button"
					onclick={() => api.togglePause()}
					class="group relative mx-auto overflow-hidden rounded-[1.75rem] shadow-2xl ring-1 ring-foreground/10 transition-transform duration-300 ease-out active:scale-[0.985]"
					aria-label={t('a11y.play_pause')}
				>
					{#if playback.now?.thumbnail && !artFailed}
						<img
							src={thumb(playback.now.thumbnail, 500)}
							alt=""
							onerror={() => (artFailed = true)}
							style="width:min(80vw,33vh,21rem);height:min(80vw,33vh,21rem)"
							class="object-cover"
						/>
					{:else}
						<div
							style="width:min(80vw,33vh,21rem);height:min(80vw,33vh,21rem)"
							class="flex items-center justify-center bg-muted text-muted-foreground/40"
						>
							<HugeiconsIcon icon={MusicNote01Icon} class="h-16 w-16" />
						</div>
					{/if}

				</button>

				<div class="mt-4 flex items-start gap-2">
					<div class="min-w-0 flex-1">
						<h1 class="line-clamp-2 font-heading text-[1.35rem] font-bold leading-tight [overflow-wrap:anywhere]">
							{playback.now?.title ?? t('player.not_playing')}
						</h1>
						<ArtistLine
							runs={playback.now?.artistRuns}
							text={playback.now?.artists ?? ''}
							class="mt-1 line-clamp-2 block text-sm leading-snug text-muted-foreground"
						/>
					</div>
					{#if playback.now && !local}
						<button
							type="button"
							onclick={() => toggleNowPlayingRating()}
							class="flex size-10 shrink-0 items-center justify-center rounded-full text-muted-foreground transition-colors active:bg-muted"
							aria-label={t('common.like')}
							aria-pressed={playback.rating === 'like'}
						>
							<HugeiconsIcon
								icon={FavouriteIcon}
								class="h-6 w-6 {playback.rating === 'like' ? 'fill-current text-primary' : ''}"
							/>
						</button>
					{/if}
				</div>

				<!-- Seek. Same range input the bar uses, so the theme's thumb/paint carry over. -->
				<div class="mt-2 flex w-full items-center gap-2 text-[11px] text-muted-foreground">
					<span class="min-w-[4ch] text-right tabular-nums">{fmt(shown)}</span>
					<input
						type="range"
						class="range flex-1"
						style="--pct:{playback.duration ? (shown / playback.duration) * 100 : 0}%"
						min="0"
						max={playback.duration || 0}
						value={shown}
						oninput={(e) => (seekDrag = Number((e.target as HTMLInputElement).value))}
						onchange={onSeekCommit}
						aria-label={t('player.seek')}
					/>
					<span class="min-w-[4ch] tabular-nums">{fmt(playback.duration)}</span>
				</div>
			</div>
		{/if}

		<!-- Transport. Kept below the artwork so it is in the same place on every tab. -->
		<div class="flex shrink-0 items-center justify-between px-6 pb-1 pt-2">
			{#if episode}
				<SpeedPicker class="flex size-10 items-center justify-center rounded-full text-sm" />
			{:else}
				<button
					type="button"
					onclick={() => api.toggleShuffle()}
					class="flex size-10 items-center justify-center rounded-full transition-colors active:scale-90 active:bg-muted {shuffleOn
						? 'text-primary'
						: 'text-muted-foreground'}"
					aria-label={t('player.shuffle')}
					aria-pressed={shuffleOn}
				>
					<HugeiconsIcon icon={ShuffleIcon} class="h-5 w-5" />
				</button>
			{/if}
			{#if episode}
				<button
					type="button"
					onclick={() => skipBy(-SKIP_SECS)}
					class="flex size-12 items-center justify-center rounded-full text-foreground transition-transform active:scale-90 active:bg-muted"
					aria-label={t('player.skip_back', { seconds: SKIP_SECS })}
				>
					<HugeiconsIcon icon={GoBackward15SecIcon} class="h-7 w-7" />
				</button>
			{:else}
				<button
					type="button"
					onclick={() => api.prevTrack()}
					class="flex size-12 items-center justify-center rounded-full text-foreground transition-transform active:scale-90 active:bg-muted"
					aria-label={t('player.previous')}
				>
					<HugeiconsIcon icon={PreviousIcon} class="h-7 w-7" />
				</button>
			{/if}
			<Button
				variant="default"
				size="icon"
				class="size-16 rounded-full shadow-lg shadow-primary/20 transition-transform active:scale-95"
				onclick={() => api.togglePause()}
				aria-label={playback.paused ? t('player.play') : t('player.pause')}
			>
				<HugeiconsIcon
					icon={PauseIcon}
					altIcon={PlayIcon}
					showAlt={playback.paused}
					class="h-7 w-7"
				/>
			</Button>
			{#if episode}
				<button
					type="button"
					onclick={() => skipBy(SKIP_SECS)}
					class="flex size-12 items-center justify-center rounded-full text-foreground transition-transform active:scale-90 active:bg-muted"
					aria-label={t('player.skip_forward', { seconds: SKIP_SECS })}
				>
					<HugeiconsIcon icon={GoForward15SecIcon} class="h-7 w-7" />
				</button>
			{:else}
				<button
					type="button"
					onclick={() => api.nextTrack()}
					class="flex size-12 items-center justify-center rounded-full text-foreground transition-transform active:scale-90 active:bg-muted"
					aria-label={t('player.next')}
				>
					<HugeiconsIcon icon={NextIcon} class="h-7 w-7" />
				</button>
			{/if}
			{#if !episode}
				<button
					type="button"
					onclick={cycleRepeat}
				class="flex size-10 items-center justify-center rounded-full transition-colors active:scale-90 active:bg-muted {repeat !== 'off'
					? 'text-primary'
					: 'text-muted-foreground'}"
				aria-label={t('player.repeat_state', {
					state:
						repeat === 'off'
							? t('player.repeat_off')
							: repeat === 'one'
								? t('player.repeat_one')
								: t('player.repeat_all')
				})}
				aria-pressed={repeat !== 'off'}
			>
				<HugeiconsIcon
					icon={RepeatIcon}
					altIcon={RepeatOne01Icon}
					showAlt={repeat === 'one'}
					class="h-5 w-5"
				/>
				</button>
			{/if}
		</div>

		<!-- Tabs: the same three panes the desktop view carries in its side column. -->
		<div class="mt-1 flex shrink-0 items-center gap-1 border-b px-3">
			{#each tabs as tab (tab)}
				<button
					type="button"
					onclick={() => (np.tab = tab)}
					class="relative flex flex-1 items-center justify-center px-2 py-2.5 text-sm font-medium transition-colors {np.tab ===
					tab
						? 'text-foreground'
						: 'text-muted-foreground'}"
				>
					{#if tab === 'queue'}
						{t('player.up_next')}
					{:else if tab === 'lyrics'}
						{t('player.lyrics')}
					{:else}
						{t('player.comments')}
					{/if}
					<span
						class="absolute inset-x-2 bottom-0 h-0.5 rounded-full bg-primary transition-all duration-300 {np.tab ===
						tab
							? 'opacity-100'
							: 'opacity-0'}"
					></span>
				</button>
			{/each}
		</div>

		<div class="flex min-h-0 flex-1 flex-col overflow-hidden">
			{#if np.tab === 'queue'}
				<QueueList />
			{:else if np.tab === 'comments'}
				<CommentsView />
			{:else}
				<LyricsView expanded={false} compact={true} />
			{/if}
		</div>
	</div>
</div>

{#if cinematicMounted}
	<!-- Cinematic lyrics: the whole screen, the cover blurred behind the lines, and a minimal
	     transport at the bottom. Mounted once and slid out on close, so reopening keeps the
	     lyrics list and its scroll position instead of refetching. -->
	<div
		class="cinematic-lyrics fixed inset-0 z-40 flex flex-col overflow-hidden bg-background {lyricView.full
			? 'is-open'
			: 'is-closed'}"
		aria-hidden={!lyricView.full}
		inert={!lyricView.full}
	>
		{#if playback.now?.thumbnail}
			<div
				class="pointer-events-none absolute inset-0 scale-125 bg-cover bg-center opacity-25 blur-2xl"
				style="background-image:url({thumb(playback.now.thumbnail, 120)})"
			></div>
			<div class="pointer-events-none absolute inset-0 bg-gradient-to-b from-background/40 via-background/70 to-background"></div>
		{/if}

		<header
			class="relative z-10 flex shrink-0 items-center gap-2 px-2 pb-1"
			style="padding-top:max(0.5rem, env(safe-area-inset-top))"
		>
			<button
				type="button"
				onclick={() => (lyricView.full = false)}
				class="flex size-11 items-center justify-center rounded-full text-muted-foreground transition-colors active:bg-muted"
				aria-label={t('player.shrink_lyrics')}
			>
				<HugeiconsIcon icon={Minimize01Icon} class="h-5 w-5" />
			</button>
			<div class="min-w-0 flex-1 text-center">
				<p class="truncate text-sm font-semibold">{playback.now?.title ?? ''}</p>
				<p class="truncate text-xs text-muted-foreground">{playback.now?.artists ?? ''}</p>
			</div>
			<span class="size-11 shrink-0"></span>
		</header>

		<div class="relative z-0 flex min-h-0 flex-1 flex-col">
			<LyricsView expanded={true} />
		</div>

		<div
			class="relative z-10 flex shrink-0 items-center justify-center gap-8 px-6 pt-2"
			style="padding-bottom:max(1rem, env(safe-area-inset-bottom))"
		>
			<button
				type="button"
				onclick={() => api.prevTrack()}
				class="flex size-12 items-center justify-center rounded-full text-foreground transition-transform active:scale-90 active:bg-muted"
				aria-label={t('player.previous')}
			>
				<HugeiconsIcon icon={PreviousIcon} class="h-6 w-6" />
			</button>
			<Button
				variant="default"
				size="icon"
				class="size-14 rounded-full transition-transform active:scale-95"
				onclick={() => api.togglePause()}
				aria-label={playback.paused ? t('player.play') : t('player.pause')}
			>
				<HugeiconsIcon
					icon={PauseIcon}
					altIcon={PlayIcon}
					showAlt={playback.paused}
					class="h-6 w-6"
				/>
			</Button>
			<button
				type="button"
				onclick={() => api.nextTrack()}
				class="flex size-12 items-center justify-center rounded-full text-foreground transition-transform active:scale-90 active:bg-muted"
				aria-label={t('player.next')}
			>
				<HugeiconsIcon icon={NextIcon} class="h-6 w-6" />
			</button>
		</div>
	</div>
{/if}
