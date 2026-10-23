<script lang="ts">
	import { onMount } from 'svelte';
	import { HugeiconsIcon } from '@hugeicons/svelte';
	import { GoogleIcon, Key01Icon, Loading03Icon } from '@hugeicons/core-free-icons';
	import * as Dialog from '$lib/components/ui/dialog';
	import { Button } from '$lib/components/ui/button';
	import * as api from '$lib/api';
	import { auth } from '$lib/player.svelte';
	import { signin } from '$lib/signin.svelte';

	let cookie = $state('');
	let cookieBusy = $state(false);
	let showCookie = $state(false);
	let starting = $state(false);
	let ready = $state(false);

	onMount(() => {
		// Ignore the ghost click that can land on the sheet's primary button as it opens under the
		// finger that just tapped "Sign in" in the account menu.
		const arm = setTimeout(() => (ready = true), 350);
		let live = true;
		const offDone = api.onLoginDone(() => {
			if (!live) return;
			starting = false;
			signin.busy = false;
			signin.open = false;
		});
		const offError = api.onLoginError((message) => {
			if (!live) return;
			starting = false;
			signin.busy = false;
			signin.error = message;
		});
		return () => {
			clearTimeout(arm);
			live = false;
			offDone.then((u) => u()).catch(() => {});
			offError.then((u) => u()).catch(() => {});
		};
	});

	// A successful sign-in (from either path) closes the sheet.
	$effect(() => {
		if (auth.account?.signedIn && signin.open) signin.open = false;
	});

	async function google() {
		if (starting) return;
		starting = true;
		signin.error = null;
		signin.busy = true;
		// If the native sign-in activity cannot start, the invoke can sit unresolved behind a
		// broken bridge. Never leave the sheet on "Waiting" forever.
		const timer = setTimeout(() => {
			if (!starting) return;
			starting = false;
			signin.busy = false;
			signin.error = "The Google sign-in window didn't open. Use the cookie option below.";
		}, 5000);
		try {
			await api.loginWebview();
			// The Google window/activity is open; its own UI is the progress indicator.
		} catch (e) {
			signin.error = String(e);
		} finally {
			clearTimeout(timer);
			starting = false;
			signin.busy = false;
		}
	}

	async function connectCookie() {
		const value = cookie.trim();
		if (!value || cookieBusy) return;
		cookieBusy = true;
		signin.error = null;
		try {
			await api.signInCookie(value);
			cookie = '';
			cookieBusy = false;
			signin.open = false;
		} catch (e) {
			cookieBusy = false;
			signin.error = String(e);
		}
	}
</script>

<Dialog.Root bind:open={signin.open}>
	<Dialog.Content
		class="max-sm:max-h-[92dvh] max-sm:max-w-[calc(100%-1.5rem)] max-sm:pt-[max(1.25rem,env(safe-area-inset-top))] sm:max-w-md"
		onInteractOutside={() => (signin.open = false)}
	>
		<Dialog.Header>
			<Dialog.Title class="font-heading text-xl font-bold">Sign in to YouTube Music</Dialog.Title>
			<Dialog.Description class="text-sm text-muted-foreground">
				Your library, playlists, likes and uploads, on this phone.
			</Dialog.Description>
		</Dialog.Header>

		{#if signin.error}
			<div class="rounded-xl border border-destructive/30 bg-destructive/10 p-3 text-xs leading-relaxed text-destructive">
				{signin.error}
			</div>
		{/if}

		<div class="flex flex-col gap-3 pt-2">
			<Button
				class="h-12 w-full gap-2 rounded-2xl text-sm font-semibold"
				onclick={google}
				disabled={!ready || starting}
			>
				{#if starting}
					<HugeiconsIcon icon={Loading03Icon} class="h-5 w-5 animate-spin" />
					Waiting for Google…
				{:else}
					<HugeiconsIcon icon={GoogleIcon} class="h-5 w-5" />
					Sign in with Google
				{/if}
			</Button>
			<p class="px-1 text-[11px] leading-snug text-muted-foreground">
				Opens Google's own sign-in page in the app. Google sometimes refuses embedded browsers;
				if that happens, use the cookie option below.
			</p>

			<div class="flex items-center gap-3 py-1 text-[11px] uppercase tracking-wide text-muted-foreground">
				<span class="h-px flex-1 bg-border"></span>
				or
				<span class="h-px flex-1 bg-border"></span>
			</div>

			<button
				type="button"
				class="flex w-full cursor-pointer items-center justify-center gap-2 rounded-xl border px-4 py-3 text-sm font-medium transition-colors active:bg-muted"
				onclick={() => (showCookie = !showCookie)}
			>
				<HugeiconsIcon icon={Key01Icon} class="h-4 w-4" />
				{showCookie ? 'Hide the cookie option' : 'Use a cookie instead'}
			</button>

			{#if showCookie}
				<div class="rounded-xl border bg-muted/30 p-3">
					<p class="text-xs leading-relaxed text-muted-foreground">
						On a computer, open <strong>music.youtube.com</strong> and sign in. Either copy the
						whole <strong>Cookie</strong> request header from DevTools → Network, or export a
						<strong>cookies.txt</strong> with a browser extension and paste its contents. Both
						work here.
					</p>
					<textarea
						bind:value={cookie}
						rows="5"
						spellcheck="false"
						autocapitalize="off"
						autocomplete="off"
						placeholder="VISITOR_INFO1_LIVE=…; SAPISID=…; …"
						class="mt-2 w-full resize-none rounded-lg border bg-background p-2 font-mono text-[10px] leading-snug outline-none focus-visible:ring-2 focus-visible:ring-ring"
					></textarea>
					<Button
						class="mt-2 h-11 w-full rounded-xl"
						variant="outline"
						disabled={!cookie.trim() || cookieBusy}
						onclick={connectCookie}
					>
						{cookieBusy ? 'Connecting…' : 'Connect with this cookie'}
					</Button>
				</div>
			{/if}
		</div>
	</Dialog.Content>
</Dialog.Root>
