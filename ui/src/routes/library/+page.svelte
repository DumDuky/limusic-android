<script module lang="ts">
	// Module scope, so returning to the library (back from an album you opened, or via the sidebar)
	// keeps the tab you were on instead of snapping to All.
	let lastTab = 'all';
</script>

<script lang="ts">
	import { onMount, untrack } from 'svelte';
	import { page } from '$app/state';
	import { goto } from '$app/navigation';
	import { HugeiconsIcon } from '@hugeicons/svelte';
	import {
		Add01Icon,
		CloudDownloadIcon,
		CloudSyncIcon,
		CloudUploadIcon,
		DriveIcon,
		MusicNote01Icon,
		MusicNoteSquare02Icon,
		Playlist02Icon,
		SlidersHorizontalIcon,
		Sorting01Icon,
		SpotifyIcon,
		SquareStackIcon,
		UserCheck01Icon,
		UserSharingIcon,
		UserCircleIcon
	} from '@hugeicons/core-free-icons';
	import { Button } from '$lib/components/ui/button';
	import * as Dialog from '$lib/components/ui/dialog';
	import * as Tabs from '$lib/components/ui/tabs';
	import * as Tooltip from '$lib/components/ui/tooltip';
	import LibrarySongs from '$lib/components/LibrarySongs.svelte';
	import LocalMusic from '$lib/components/LocalMusic.svelte';
	import MediaCard from '$lib/components/MediaCard.svelte';
	import MediaCardSkeleton from '$lib/components/MediaCardSkeleton.svelte';
	import ErrorState from '$lib/components/ErrorState.svelte';
	import type { BrowseItem } from '$lib/api';
	import { ON_REPEAT_ID, LIKED_MUSIC_ID } from '$lib/api';
	import {
		auth,
		personal,
		toast,
		ui,
		library,
		loadLibrary,
		loadLibraryExtras,
		loadUploadAlbums,
		openNewPlaylist,
		syncSavedToYouTube
	} from '$lib/player.svelte';
	import { mergeSaved, unsynced } from '$lib/personal';
	import { reveal } from '$lib/reveal.svelte';
	import { vp } from '$lib/mobile.svelte';
	import { openSignIn } from '$lib/signin.svelte';
	import { t } from '$lib/i18n.svelte';
	import { openImport } from '$lib/import.svelte';
	import ExperimentalBadge from '$lib/components/ExperimentalBadge.svelte';

	// `?tab=local` so anything that sends you back here (an album whose files were deleted) lands
	// on the tab you came from instead of a sign-in prompt.
	let tab = $state(page.url.searchParams.get('tab') ?? lastTab);
	$effect(() => {
		lastTab = tab;
	});
	// Uploads splits three ways (all / songs / albums): YouTube Music takes uploaded albums too, and
	// they are a card grid rather than rows, so they can't just join the track list.
	let uploadTab = $state('all');
	// Artists splits like YouTube Music's: the artists behind your songs, or the ones you subscribe
	// to. Only the second can be taken out of the library (an unsubscribe); the first leaves with
	// its songs.
	let artistTab = $state('artists');

	// Everything here lives in the shared `library` store, so a revisit renders the cached grid
	// immediately and the forced refresh below swaps in fresh data behind it. What was saved on this
	// machine merges in per tab (`mergeSaved`), which is the whole library when signed out.
	const playlists = $derived(mergeSaved(personal, library.items, 'playlist'));
	const albums = $derived(mergeSaved(personal, library.albums, 'album'));
	const artists = $derived(mergeSaved(personal, library.artists, 'artist'));
	const subscriptions = $derived(mergeSaved(personal, library.subscriptions, 'artist'));
	const all = $derived([...playlists, ...albums, ...artists]);
	// One per tab rather than one shared instance reset on switch: an `$effect` reset lands
	// after the render it is meant to govern, so switching tabs would build the new tab's grid
	// against the old tab's count and immediately tear the excess back down. A tab keeping its
	// own depth also means coming back to one lands where you left it.
	const rvAll = reveal();
	const rvPlaylists = reveal();
	const rvAlbums = reveal();
	const rvArtists = reveal();
	const rvSubscriptions = reveal();
	const rvUploadsAll = reveal();
	const rvUploadAlbums = reveal();
	const loading = $derived((library.loading || library.extrasLoading) && !all.length);
	const error = $derived(library.error ?? library.extrasError);
	// Only the empty states differ: signed out there is no account library to be missing yet.
	const signedOut = $derived(!auth.account?.signedIn);
	// What the sync button has left to push. Synced rows stay in the local library (they are what
	// the user still has after signing out), so counting all of `personal.saved` would nag forever.
	const toSync = $derived(unsynced(personal));

	// --- Phone library layout ---------------------------------------------------------------
	// A phone gets one vertically scrolling page with every section on it instead of the desktop
	// tab rail (the user has to tap a filter to see anything otherwise). Hidden sections/playlists
	// and the card sort live in localStorage: they are presentation, not account state.
	type LibraryPrefs = {
		hiddenSections: string[];
		hiddenIds: string[];
		sort: 'default' | 'name';
	};
	const PREFS_KEY = 'limusic-library-mobile';
	const DEFAULT_PREFS: LibraryPrefs = { hiddenSections: [], hiddenIds: [], sort: 'default' };

	function readLibraryPrefs(): LibraryPrefs {
		if (typeof localStorage === 'undefined') return { ...DEFAULT_PREFS };
		try {
			const raw = localStorage.getItem(PREFS_KEY);
			if (!raw) return { ...DEFAULT_PREFS };
			const parsed = JSON.parse(raw) as Partial<LibraryPrefs>;
			return {
				hiddenSections: Array.isArray(parsed.hiddenSections) ? parsed.hiddenSections : [],
				hiddenIds: Array.isArray(parsed.hiddenIds) ? parsed.hiddenIds : [],
				sort: parsed.sort === 'name' ? 'name' : 'default'
			};
		} catch {
			return { ...DEFAULT_PREFS };
		}
	}

	let prefs = $state<LibraryPrefs>(readLibraryPrefs());
	$effect(() => {
		if (typeof localStorage === 'undefined') return;
		try {
			localStorage.setItem(PREFS_KEY, JSON.stringify(prefs));
		} catch {}
	});
	

	const sectionOn = (id: string) => !prefs.hiddenSections.includes(id);
	const cardVisible = (item: BrowseItem) => !prefs.hiddenIds.includes(item.id);
	function toggleSection(id: string) {
		prefs.hiddenSections = sectionOn(id)
			? [...prefs.hiddenSections, id]
			: prefs.hiddenSections.filter((x) => x !== id);
	}
	function toggleHiddenPlaylist(id: string) {
		prefs.hiddenIds = prefs.hiddenIds.includes(id)
			? prefs.hiddenIds.filter((x) => x !== id)
			: [...prefs.hiddenIds, id];
	}
	const sortCards = (items: BrowseItem[]) =>
		prefs.sort === 'name'
			? [...items].sort((a, b) =>
					a.title.localeCompare(b.title, undefined, { sensitivity: 'base' })
				)
			: items;

	const mobilePlaylists = $derived(sortCards(playlists.filter(cardVisible)));
	const mobileAlbums = $derived(sortCards(albums.filter(cardVisible)));
	const mobileArtists = $derived(sortCards(artists.filter(cardVisible)));
	const mobileSubscriptions = $derived(sortCards(subscriptions.filter(cardVisible)));
	const mobileUploadAlbums = $derived(sortCards(library.uploadAlbums.filter(cardVisible)));
	const hideCandidates = $derived.by(() => {
		const seen = new Set<string>();
		const out: BrowseItem[] = [];
		for (const item of [...playlists, ...all]) {
			if (!seen.has(item.id) && (item.kind === 'playlist' || item.id === ON_REPEAT_ID || item.id === LIKED_MUSIC_ID)) {
				seen.add(item.id);
				out.push(item);
			}
		}
		return out;
	});
	const librarySections = $derived([
		{ id: 'offline', label: 'Offline' },
		{ id: 'playlists', label: t('library.playlists_tab') },
		{ id: 'albums', label: t('library.albums_tab') },
		{ id: 'artists', label: t('library.artists_tab') },
		{ id: 'subscriptions', label: t('library.subscriptions_tab') },
		{ id: 'songs', label: t('library.songs_tab') },
		{ id: 'uploads', label: t('library.uploads_tab') }
	]);

	onMount(load);

	// Only when the tab is opened: most accounts have no uploads at all, so this stays off the
	// Library's own load. `untrack` because the loader writes the very state it reads to decide
	// whether to run, which would otherwise re-trigger this effect forever.
	$effect(() => {
		if (tab === 'uploads') untrack(() => loadUploadAlbums());
	});
	$effect(() => {
		if (vp.compact) untrack(() => loadUploadAlbums());
	});

	function load() {
		loadLibrary(true);
		loadLibraryExtras(true);
	}

	let syncing = $state(false);
	async function sync() {
		if (syncing) return;
		syncing = true;
		const n = toSync.length;
		try {
			const { synced, failed } = await syncSavedToYouTube();
			if (failed && synced) toast(t('toasts.synced_partial', { synced, total: n, failed }));
			else if (failed) toast.error(t('toasts.synced_none', { failed }));
			else toast.success(t('toasts.synced_all', { count: synced }));
		} catch (e) {
			toast.error(String(e));
		} finally {
			syncing = false;
		}
	}
</script>

{#snippet grid(items: BrowseItem[], empty: string, rv: ReturnType<typeof reveal>, nudge = false)}
	{#if items.length}
		<div class="card-grid content-in">
			{#each items.slice(0, rv.count(items.length)) as item (item.kind + item.id)}
				<MediaCard {item} />
			{/each}
		</div>
		<!-- Outside the grid, or it would be laid out as a cell. -->
		{#if rv.more(items.length)}<div {@attach rv.sentinel}></div>{/if}
	{:else}
		<p class="text-sm text-muted-foreground">{empty}</p>
		<!-- An empty library is most likely a new one, and a new one is often someone coming from
		     Spotify (#375). Gone as soon as there is anything here, so it never needs dismissing. -->
		{#if nudge}
		<button
			class="mt-4 flex max-w-md cursor-pointer items-center gap-4 rounded-2xl border p-4 text-left transition-colors hover:bg-accent/10"
			onclick={() => openImport()}
		>
			<HugeiconsIcon icon={SpotifyIcon} class="h-8 w-8 shrink-0 text-primary" />
			<span>
				<span class="flex items-center gap-2 text-sm font-medium">
					{t('import.nudge_title')}
					<ExperimentalBadge />
				</span>
				<span class="block text-xs text-muted-foreground">{t('import.nudge_desc')}</span>
			</span>
		</button>
		{/if}
	{/if}
{/snippet}

<div class="p-6">
	{#if !auth.account?.signedIn}
		<!-- The main entry point for signing in on a phone: the account control is a small avatar
		     in the nav, and this is the page where an empty library otherwise looks broken. -->
		<div class="mb-6 flex items-center gap-3 rounded-2xl border bg-card p-4 shadow-sm">
			<div class="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-primary/10 text-primary">
				<HugeiconsIcon icon={UserCircleIcon} class="h-6 w-6" />
			</div>
			<div class="min-w-0 flex-1">
				<p class="text-sm font-semibold">Sign in to YouTube Music</p>
				<p class="text-xs leading-snug text-muted-foreground">
					Your library, playlists, likes and uploads.
				</p>
			</div>
			<Button class="h-11 shrink-0 rounded-xl px-4" onclick={openSignIn}>Sign in</Button>
		</div>
	{/if}
	<div class="library-head mb-6 flex items-center justify-between">
		<h1 class="font-heading text-2xl font-bold">{t('library.title')}</h1>
		<div class="flex items-center gap-2">
			<!-- Only with something to push: saves made before signing in, which live on this
			     machine until this button puts them on the account. -->
			{#if auth.account?.signedIn && toSync.length}
				<!-- A cloud glyph with a number on it says nothing about what pressing it does, and
				     that's a write to someone's YouTube account. Hence a real tooltip rather than the
				     `title` this app uses elsewhere: it has to be read before the click, not after a
				     second of hovering. `child` keeps our own Button as the trigger element. -->
				<Tooltip.Provider delayDuration={150}>
					<Tooltip.Root>
						<Tooltip.Trigger>
							{#snippet child({ props })}
								<Button
									{...props}
									variant="outline"
									size="icon-sm"
									onclick={sync}
									disabled={syncing}
									aria-label={t('a11y.sync_to_ytm', { count: toSync.length })}
								>
									<span class="relative">
										<HugeiconsIcon
											icon={CloudSyncIcon}
											class="h-4 w-4 {syncing ? 'animate-pulse' : ''}"
										/>
										<!-- ring-background so the count reads over the icon's stroke (as in
										     Titlebar). -->
										<span
											class="absolute -right-2 -top-1.5 min-w-3.5 rounded-full bg-accent px-[3px] text-[9px] font-semibold leading-[0.875rem] text-accent-foreground ring-[1.5px] ring-background"
										>
											{toSync.length}
										</span>
									</span>
								</Button>
							{/snippet}
						</Tooltip.Trigger>
						<Tooltip.Content side="bottom">
							{syncing
								? t('common.loading')
								: t('library.sync_idle_tooltip', { count: toSync.length })}
						</Tooltip.Content>
					</Tooltip.Root>
				</Tooltip.Provider>
			{/if}
			<Button
				variant="outline"
				size="sm"
				class="gap-2"
				onclick={() => (prefs.sort = prefs.sort === 'name' ? 'default' : 'name')}
				title={prefs.sort === 'name' ? 'Sorted by name' : 'YouTube order'}
			>
				<HugeiconsIcon icon={Sorting01Icon} class="h-4 w-4" />
				{prefs.sort === 'name' ? 'A–Z' : 'Sort'}
			</Button>
			<Button
				variant="outline"
				size="sm"
				class="gap-2"
				onclick={() => (ui.customizeOpen = true)}
			>
				<HugeiconsIcon icon={SlidersHorizontalIcon} class="h-4 w-4" /> Customize
			</Button>
			<Button
				variant="outline"
				size="sm"
				class="gap-2"
				title={t('import.button_tooltip')}
				onclick={() => openImport()}
			>
				<HugeiconsIcon icon={SpotifyIcon} class="h-4 w-4" /> {t('import.button')}
				<ExperimentalBadge />
			</Button>
			<!-- Signed out too: a playlist can live on this machine with no account (#251). -->
			<Button variant="outline" size="sm" class="gap-2" onclick={() => openNewPlaylist()}>
				<HugeiconsIcon icon={Add01Icon} class="h-4 w-4" /> {t('nav.new_playlist')}
			</Button>
		</div>
	</div>


	<!-- The tabs always render: Local music needs neither an account nor a connection. -->
	{#if vp.compact}
		<!-- Phone: every section on one vertical page. No tab has to be opened to see what is in
		     the library; Customize hides sections/playlists and Sort changes the card order. -->
		<div class="library-mobile space-y-9">
			{#if sectionOn('offline')}
				<section>
					<h2 class="library-section-title">Offline</h2>
					<button
						type="button"
						class="flex w-full items-center gap-3 rounded-2xl border bg-card p-4 text-left transition active:scale-[0.99]"
						onclick={() => goto('/offline')}
					>
						<span class="flex size-12 shrink-0 items-center justify-center rounded-xl bg-primary/10 text-primary">
							<HugeiconsIcon icon={CloudDownloadIcon} class="h-6 w-6" />
						</span>
						<span class="min-w-0 flex-1">
							<span class="block text-sm font-semibold">Offline downloads</span>
							<span class="block text-xs text-muted-foreground">
								Saved playlists, albums and songs, playable without internet
							</span>
						</span>
						<span class="text-xl text-muted-foreground">›</span>
					</button>
				</section>
			{/if}
			{#if sectionOn('playlists')}
				<section>
					<h2 class="library-section-title">{t('library.playlists_tab')}</h2>
					{@render grid(mobilePlaylists, t('library.no_saved_playlists'), rvPlaylists)}
				</section>
			{/if}
			{#if sectionOn('albums')}
				<section>
					<h2 class="library-section-title">{t('library.albums_tab')}</h2>
					{@render grid(mobileAlbums, t('library.no_saved_albums'), rvAlbums)}
				</section>
			{/if}
			{#if sectionOn('artists')}
				<section>
					<h2 class="library-section-title">{t('library.artists_tab')}</h2>
					{@render grid(mobileArtists, t('library.no_artists'), rvArtists)}
				</section>
			{/if}
			{#if sectionOn('subscriptions')}
				<section>
					<h2 class="library-section-title">{t('library.subscriptions_tab')}</h2>
					{@render grid(mobileSubscriptions, t('library.no_subscriptions'), rvSubscriptions)}
				</section>
			{/if}
			{#if sectionOn('songs')}
				<section>
					<h2 class="library-section-title">{t('library.songs_tab')}</h2>
					{#if signedOut}
						<p class="text-sm text-muted-foreground">{t('library.songs_signed_out')}</p>
					{:else}
						<LibrarySongs />
					{/if}
				</section>
			{/if}
			{#if sectionOn('uploads')}
				<section>
					<h2 class="library-section-title">{t('library.uploads_tab')}</h2>
					{#if signedOut}
						<p class="text-sm text-muted-foreground">{t('library.uploads_signed_out')}</p>
					{:else}
						<LibrarySongs uploads />
						{#if mobileUploadAlbums.length}
							<h3 class="mb-3 mt-6 font-heading text-base font-semibold">{t('common.albums')}</h3>
							{@render grid(mobileUploadAlbums, '', rvUploadsAll)}
						{/if}
					{/if}
				</section>
			{/if}
		</div>
	{:else}
	<Tabs.Root bind:value={tab}>
		<Tabs.List class="mb-4">
			<Tabs.Trigger value="all">
				<HugeiconsIcon icon={SquareStackIcon} class="h-4 w-4" /> {t('common.all')}
			</Tabs.Trigger>
			<Tabs.Trigger value="playlists">
				<HugeiconsIcon icon={Playlist02Icon} class="h-4 w-4" /> {t('library.playlists_tab')}
			</Tabs.Trigger>
			<Tabs.Trigger value="albums">
				<HugeiconsIcon icon={MusicNoteSquare02Icon} class="h-4 w-4" /> {t('library.albums_tab')}
			</Tabs.Trigger>
			<Tabs.Trigger value="artists">
				<HugeiconsIcon icon={UserSharingIcon} class="h-4 w-4" /> {t('library.artists_tab')}
			</Tabs.Trigger>
			<Tabs.Trigger value="songs">
				<HugeiconsIcon icon={MusicNote01Icon} class="h-4 w-4" /> {t('library.songs_tab')}
			</Tabs.Trigger>
			<Tabs.Trigger value="uploads">
				<HugeiconsIcon icon={CloudUploadIcon} class="h-4 w-4" /> {t('library.uploads_tab')}
			</Tabs.Trigger>
			{#if !vp.android}
				<Tabs.Trigger value="local">
					<HugeiconsIcon icon={DriveIcon} class="h-4 w-4" /> {t('library.local_tab')}
				</Tabs.Trigger>
			{/if}
		</Tabs.List>
		<!-- Every branch below is gated on `tab`, because bits-ui never unmounts an inactive panel: it
		     renders every one and hides the inactive ones. Left alone, opening Library builds each card twice
		     (once for All, once for its own tab) and mounts the whole Local tab, disk scan included,
		     for a panel you cannot see. -->
		<!-- Songs, Uploads and Local stand apart: two are track lists rather than card grids, the
		     third needs neither an account nor a connection, and the states below fit none of them. -->
		<Tabs.Content value="songs">
			{#if tab === 'songs'}
				{#if signedOut}
					<p class="text-sm text-muted-foreground">{t('library.songs_signed_out')}</p>
				{:else}
					<LibrarySongs />
				{/if}
			{/if}
		</Tabs.Content>
		<Tabs.Content value="uploads">
			{#if tab === 'uploads'}
				{#if signedOut}
					<p class="text-sm text-muted-foreground">{t('library.uploads_signed_out')}</p>
				{:else}
					<!-- `line` rather than the pill row above it: two identical pill rows stacked read as
					     one control drawn twice. -->
					<Tabs.Root bind:value={uploadTab}>
						<Tabs.List variant="line" class="mb-4">
							<Tabs.Trigger value="all">
								<HugeiconsIcon icon={SquareStackIcon} class="h-4 w-4" /> {t('common.all')}
							</Tabs.Trigger>
							<Tabs.Trigger value="songs">
								<HugeiconsIcon icon={MusicNote01Icon} class="h-4 w-4" /> {t('common.songs')}
							</Tabs.Trigger>
							<Tabs.Trigger value="albums">
								<HugeiconsIcon icon={MusicNoteSquare02Icon} class="h-4 w-4" /> {t('common.albums')}
							</Tabs.Trigger>
						</Tabs.List>
						<Tabs.Content value="all">
							{#if uploadTab === 'all'}
								<LibrarySongs uploads limit={20} onSeeAll={() => (uploadTab = 'songs')} />
								{#if library.uploadAlbums.length}
									<h2 class="mb-3 mt-8 font-heading text-lg font-semibold">{t('common.albums')}</h2>
									{@render grid(library.uploadAlbums, '', rvUploadsAll)}
								{/if}
							{/if}
						</Tabs.Content>
						<Tabs.Content value="songs">
							{#if uploadTab === 'songs'}<LibrarySongs uploads />{/if}
						</Tabs.Content>
						<Tabs.Content value="albums">
							{#if uploadTab === 'albums'}
								{#if library.uploadAlbumsLoading && !library.uploadAlbums.length}
									<div class="card-grid">
										{#each Array(6) as _, i (i)}
											<MediaCardSkeleton />
										{/each}
									</div>
								{:else if library.uploadAlbumsError && !library.uploadAlbums.length}
									<ErrorState
										message={library.uploadAlbumsError}
										onRetry={() => loadUploadAlbums(true)}
									/>
								{:else}
									{@render grid(
										library.uploadAlbums,
										t('library.no_upload_albums'),
										rvUploadAlbums
									)}
								{/if}
							{/if}
						</Tabs.Content>
					</Tabs.Root>
				{/if}
			{/if}
		</Tabs.Content>
		{#if !vp.android}
			<Tabs.Content value="local">{#if tab === 'local'}<LocalMusic />{/if}</Tabs.Content>
		{/if}
		{#if tab === 'local' || tab === 'songs' || tab === 'uploads'}
			<!-- nothing else: the grid states below have no bearing on these three -->
		{:else if loading}
			<div class="card-grid">
				{#each Array(12) as _, i (i)}
					<MediaCardSkeleton />
				{/each}
			</div>
		{:else if error && !all.length}
			<!-- Only when there is nothing to fall back on. Now that the grid is cached across visits, a
			     refresh that fails should leave the library you were looking at on screen. -->
			<ErrorState message={error} onRetry={load} />
		{:else}
			<Tabs.Content value="all">
				{#if tab === 'all'}
					{@render grid(
						all,
						signedOut ? t('library.empty_signed_out') : t('library.empty'),
						rvAll,
						true
					)}
				{/if}
			</Tabs.Content>
			<Tabs.Content value="playlists">
				{#if tab === 'playlists'}
					{@render grid(
						playlists,
						t('library.no_saved_playlists'),
						rvPlaylists,
						true
					)}
				{/if}
			</Tabs.Content>
			<Tabs.Content value="albums">
				{#if tab === 'albums'}
					{@render grid(
						albums,
						t('library.no_saved_albums'),
						rvAlbums
					)}
				{/if}
			</Tabs.Content>
			<Tabs.Content value="artists">
				{#if tab === 'artists' && signedOut}
					{@render grid(artists, t('library.no_saved_artists'), rvArtists)}
				{:else if tab === 'artists'}
					<!-- `line`, same as Uploads: a second pill row would read as the first drawn twice. -->
					<Tabs.Root bind:value={artistTab}>
						<Tabs.List variant="line" class="mb-4">
							<Tabs.Trigger value="artists">
								<HugeiconsIcon icon={UserSharingIcon} class="h-4 w-4" /> {t('library.artists_tab')}
							</Tabs.Trigger>
							<Tabs.Trigger value="subscriptions">
								<HugeiconsIcon icon={UserCheck01Icon} class="h-4 w-4" /> {t('library.subscriptions_tab')}
							</Tabs.Trigger>
						</Tabs.List>
						<Tabs.Content value="artists">
							{#if artistTab === 'artists'}
								<!-- Unmerged: what was saved here is a subscription, and lists under that. -->
								{@render grid(library.artists, t('library.no_artists'), rvArtists)}
							{/if}
						</Tabs.Content>
						<Tabs.Content value="subscriptions">
							{#if artistTab === 'subscriptions'}
								{@render grid(subscriptions, t('library.no_subscriptions'), rvSubscriptions)}
							{/if}
						</Tabs.Content>
					</Tabs.Root>
				{/if}
			</Tabs.Content>
		{/if}
	</Tabs.Root>
	{/if}

	<Dialog.Root bind:open={ui.customizeOpen}>
		<Dialog.Content class="max-h-[88dvh] overflow-y-auto max-sm:max-w-[calc(100%-1rem)]">
			<Dialog.Header>
				<Dialog.Title class="font-heading text-xl font-bold">Customize library</Dialog.Title>
				<Dialog.Description class="text-sm text-muted-foreground">
					Choose what appears on the Library page and how it is ordered. Hiding here only
					changes Limusic; nothing is removed from YouTube Music.
				</Dialog.Description>
			</Dialog.Header>

			<div class="space-y-7">
				<section>
					<h3 class="mb-2 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
						Sections
					</h3>
					<div class="overflow-hidden rounded-xl border">
						{#each librarySections as section (section.id)}
							<label class="flex cursor-pointer items-center justify-between gap-3 border-b px-3 py-3 last:border-b-0">
								<span class="text-sm font-medium">{section.label}</span>
								<input
									type="checkbox"
									class="h-5 w-5 accent-[var(--primary)]"
									checked={sectionOn(section.id)}
									onchange={() => toggleSection(section.id)}
								/>
							</label>
						{/each}
					</div>
				</section>

				<section>
					<h3 class="mb-2 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
						Sort cards
					</h3>
					<div class="grid grid-cols-2 gap-2">
						<button
							type="button"
							class="rounded-xl border px-3 py-3 text-sm font-medium {prefs.sort === 'default'
								? 'border-primary bg-primary/10 text-primary'
								: 'text-muted-foreground'}"
							onclick={() => (prefs.sort = 'default')}
						>
							YouTube order
						</button>
						<button
							type="button"
							class="rounded-xl border px-3 py-3 text-sm font-medium {prefs.sort === 'name'
								? 'border-primary bg-primary/10 text-primary'
								: 'text-muted-foreground'}"
							onclick={() => (prefs.sort = 'name')}
						>
							Name A–Z
						</button>
					</div>
				</section>

				{#if hideCandidates.length}
					<section>
						<h3 class="mb-2 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
							Playlists
						</h3>
						<div class="overflow-hidden rounded-xl border">
							{#each hideCandidates as item (item.id)}
								<label class="flex cursor-pointer items-center justify-between gap-3 border-b px-3 py-3 last:border-b-0">
									<span class="min-w-0">
										<span class="block truncate text-sm font-medium">{item.title}</span>
										{#if item.subtitle}
											<span class="block truncate text-xs text-muted-foreground">{item.subtitle}</span>
										{/if}
									</span>
									<input
										type="checkbox"
										class="h-5 w-5 shrink-0 accent-[var(--primary)]"
										checked={!prefs.hiddenIds.includes(item.id)}
										onchange={() => toggleHiddenPlaylist(item.id)}
									/>
								</label>
							{/each}
						</div>
					</section>
				{/if}
			</div>
		</Dialog.Content>
	</Dialog.Root>
</div>
