<script lang="ts">
	import { onMount } from 'svelte';
	import { HugeiconsIcon } from '@hugeicons/svelte';
	import {
		CloudDownloadIcon,
		Delete02Icon,
		MusicNote01Icon,
		PlayIcon
	} from '@hugeicons/core-free-icons';
	import * as api from '$lib/api';
	import type { BrowseItem, OfflineCollection, OfflineTrack, SongItem } from '$lib/api';
	import { playFrom } from '$lib/player.svelte';
	import { toast } from '$lib/player.svelte';
	import { thumb } from '$lib/thumb';

	let tracks = $state<OfflineTrack[]>([]);
	let collections = $state<OfflineCollection[]>([]);
	let loading = $state(true);
	let busy = $state<string | null>(null);

	async function load() {
		try {
			[tracks, collections] = await Promise.all([api.offlineList(), api.offlineCollections()]);
		} catch (e) {
			toast.error(String(e));
		} finally {
			loading = false;
		}
	}

	onMount(() => {
		load();
		let unlisten: (() => void) | undefined;
		api.onOfflineChanged(() => load()).then((u) => (unlisten = u));
		return () => unlisten?.();
	});

	const song = (t: OfflineTrack): SongItem => ({
		video_id: t.videoId,
		title: t.title,
		artists: t.artists,
		album: t.album,
		duration: t.duration,
		thumbnail: t.thumbnail
	});

	const collectionSource = (c: OfflineCollection): BrowseItem =>
		({
			id: `offline:${c.id}`,
			kind: 'playlist',
			title: c.title,
			subtitle: `${c.trackCount} ${c.trackCount === 1 ? 'track' : 'tracks'}`,
			thumbnail: c.thumbnail
		}) as BrowseItem;

	async function playCollection(c: OfflineCollection) {
		busy = c.id;
		try {
			const list = await api.offlineCollectionTracks(c.id);
			if (!list.length) return toast('Nothing in this download');
			playFrom(collectionSource(c), list.map(song), 0);
		} catch (e) {
			toast.error(String(e));
		} finally {
			busy = null;
		}
	}

	function playAll(start = 0) {
		if (!tracks.length) return;
		playFrom(
			{
				id: 'offline:all',
				kind: 'playlist',
				title: 'Offline',
				subtitle: `${tracks.length} tracks`
			} as BrowseItem,
			tracks.map(song),
			start
		);
	}

	async function removeTrack(t: OfflineTrack) {
		if (!confirm(`Delete the offline copy of “${t.title}”?`)) return;
		busy = t.videoId;
		try {
			await api.offlineRemoveTrack(t.videoId);
			await load();
			toast('Removed the offline copy');
		} catch (e) {
			toast.error(String(e));
		} finally {
			busy = null;
		}
	}

	async function removeCollection(c: OfflineCollection) {
		if (!confirm(`Remove “${c.title}” from offline collections? The downloaded tracks stay available.`))
			return;
		busy = c.id;
		try {
			await api.offlineRemoveCollection(c.id);
			await load();
		} catch (e) {
			toast.error(String(e));
		} finally {
			busy = null;
		}
	}
</script>

<div class="mx-auto w-full max-w-4xl px-4 pb-28 pt-4 sm:px-6">
	<div class="flex flex-wrap items-center justify-between gap-3">
		<div class="min-w-0">
			<h1 class="font-heading text-3xl font-bold tracking-tight">Offline</h1>
			<p class="mt-1 text-sm text-muted-foreground">
				Saved playlists, albums and songs play without a connection.
			</p>
		</div>
		<button
			type="button"
			class="flex items-center gap-2 rounded-full bg-primary px-5 py-2.5 text-sm font-semibold text-primary-foreground transition active:scale-95 disabled:opacity-50"
			onclick={() => playAll(0)}
			disabled={!tracks.length}
		>
			<HugeiconsIcon icon={PlayIcon} class="h-4 w-4" />
			Play all
		</button>
	</div>

	{#if loading}
		<p class="mt-10 text-sm text-muted-foreground">Loading downloads…</p>
	{:else if !tracks.length && !collections.length}
		<div class="mt-12 flex flex-col items-center gap-3 text-center text-muted-foreground">
			<div class="flex size-16 items-center justify-center rounded-2xl bg-muted">
				<HugeiconsIcon icon={CloudDownloadIcon} class="h-8 w-8 opacity-60" />
			</div>
			<p class="text-sm font-medium text-foreground">Nothing saved for offline yet</p>
			<p class="max-w-sm text-xs">
				Use the download button on a playlist or album, or “Save offline” in any song's menu.
			</p>
		</div>
	{:else}
		{#if collections.length}
			<section class="mt-7">
				<h2 class="mb-3 font-heading text-lg font-semibold">Playlists &amp; albums</h2>
				<div class="grid gap-3 sm:grid-cols-2">
					{#each collections as c (c.id)}
						<div class="flex items-center gap-3 rounded-2xl border bg-card p-3">
							{#if c.thumbnail}
								<img
									src={thumb(c.thumbnail, 120)}
									alt=""
									class="h-14 w-14 shrink-0 rounded-xl object-cover"
								/>
							{:else}
								<div class="flex h-14 w-14 shrink-0 items-center justify-center rounded-xl bg-muted">
									<HugeiconsIcon icon={MusicNote01Icon} class="h-6 w-6 opacity-50" />
								</div>
							{/if}
							<div class="min-w-0 flex-1">
								<p class="truncate text-sm font-semibold">{c.title}</p>
								<p class="text-xs text-muted-foreground">
									{c.kind === 'album' ? 'Album' : 'Playlist'} · {c.trackCount} tracks
								</p>
							</div>
							<button
								type="button"
								class="flex size-10 items-center justify-center rounded-full bg-primary text-primary-foreground transition active:scale-90 disabled:opacity-50"
								onclick={() => playCollection(c)}
								disabled={busy === c.id}
								aria-label="Play {c.title} offline"
							>
								<HugeiconsIcon icon={PlayIcon} class="h-4 w-4" />
							</button>
							<button
								type="button"
								class="flex size-9 items-center justify-center rounded-full text-muted-foreground transition hover:bg-muted active:scale-90"
								onclick={() => removeCollection(c)}
								disabled={busy === c.id}
								aria-label="Remove {c.title} from offline"
							>
								<HugeiconsIcon icon={Delete02Icon} class="h-4 w-4" />
							</button>
						</div>
					{/each}
				</div>
			</section>
		{/if}

		<section class="mt-7">
			<div class="mb-3 flex items-baseline justify-between gap-2">
				<h2 class="font-heading text-lg font-semibold">Songs</h2>
				<span class="text-xs text-muted-foreground">{tracks.length} saved</span>
			</div>
			<div class="overflow-hidden rounded-2xl border">
				{#each tracks as t, i (t.videoId)}
					<div class="flex items-center gap-3 border-b px-3 py-2.5 last:border-b-0">
						<button
							type="button"
							class="flex min-w-0 flex-1 items-center gap-3 text-left"
							onclick={() => playAll(i)}
						>
							{#if t.thumbnail}
								<img
									src={thumb(t.thumbnail, 96)}
									alt=""
									class="h-11 w-11 shrink-0 rounded-lg object-cover"
								/>
							{:else}
								<div class="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg bg-muted">
									<HugeiconsIcon icon={MusicNote01Icon} class="h-5 w-5 opacity-50" />
								</div>
							{/if}
							<span class="min-w-0 flex-1">
								<span class="block truncate text-sm font-medium">{t.title}</span>
								<span class="block truncate text-xs text-muted-foreground">{t.artists}</span>
							</span>
							{#if t.duration}
								<span class="shrink-0 text-xs tabular-nums text-muted-foreground">{t.duration}</span>
							{/if}
						</button>
						<button
							type="button"
							class="flex size-9 shrink-0 items-center justify-center rounded-full text-muted-foreground transition hover:bg-muted active:scale-90"
							onclick={() => removeTrack(t)}
							disabled={busy === t.videoId}
							aria-label="Delete offline copy of {t.title}"
						>
							<HugeiconsIcon icon={Delete02Icon} class="h-4 w-4" />
						</button>
					</div>
				{/each}
			</div>
		</section>
	{/if}
</div>
