'use client';
import React, { useState } from 'react';
import { createPortal } from 'react-dom';
import { LucideIcon, Menu, X, PlayCircle, Smartphone, AudioWaveform, Wifi, Github, FileText, MessageSquare, Shield, HelpCircle, ChevronRight, ChevronDown, LogOut, Settings } from 'lucide-react';
import Link from 'next/link';
import { useAuth } from '@/contexts/AuthContext';
import { ProfileDropdown } from '@/components/ui/profile-dropdown';

type LinkItem = {
	title: string;
	href: string;
	icon: LucideIcon;
	description?: string;
};

type NavDropdownId = 'platform' | 'resources';

export function Header() {
	const { user, logout } = useAuth();
	const [open, setOpen] = useState(false);
	const [activeMenu, setActiveMenu] = useState<NavDropdownId | null>(null);
	const navMenuRef = React.useRef<HTMLDivElement>(null);
	const scrolled = useScroll(10);

	React.useEffect(() => {
		if (!activeMenu) return;
		const onPointerDown = (e: PointerEvent) => {
			if (navMenuRef.current && !navMenuRef.current.contains(e.target as Node)) {
				setActiveMenu(null);
			}
		};
		const onKey = (e: KeyboardEvent) => {
			if (e.key === 'Escape') setActiveMenu(null);
		};
		document.addEventListener('pointerdown', onPointerDown);
		window.addEventListener('keydown', onKey);
		return () => {
			document.removeEventListener('pointerdown', onPointerDown);
			window.removeEventListener('keydown', onKey);
		};
	}, [activeMenu]);

	React.useEffect(() => {
		if (!open) {
			document.body.style.overflow = '';
			return;
		}
		document.body.style.overflow = 'hidden';
		const onKey = (e: KeyboardEvent) => {
			if (e.key === 'Escape') setOpen(false);
		};
		window.addEventListener('keydown', onKey);
		return () => {
			document.body.style.overflow = '';
			window.removeEventListener('keydown', onKey);
		};
	}, [open]);

	return (
		<header
			className={`fixed top-0 left-0 right-0 z-50 w-full border-b border-transparent transition-all duration-300 ${
				scrolled ? 'bg-[#120105]/85 backdrop-blur-md border-white/10 shadow-lg' : 'bg-transparent'
			}`}
		>
			<nav className="mx-auto flex h-16 w-full max-w-7xl items-center justify-between px-4 md:px-6">
				<div className="flex items-center gap-8">
					<Link href="/" className="flex flex-col justify-center transition-transform hover:scale-105">
						<div className="flex items-center text-2xl tracking-tight uppercase text-white leading-none mb-1" style={{ fontFamily: "'Pixer', monospace" }}>
							RHYTHM<span className="text-[#ff4d6d] ml-[1px] relative">
								X
								<span className="absolute -bottom-1 left-0 right-0 h-[2px] bg-[#ff4d6d]"></span>
							</span>
						</div>
					</Link>

					<div ref={navMenuRef} className="hidden md:flex items-center gap-2 relative z-10">
						<div
							className="relative"
							onMouseEnter={() => setActiveMenu('platform')}
							onMouseLeave={() => setActiveMenu((cur) => (cur === 'platform' ? null : cur))}
						>
							<button
								type="button"
								aria-expanded={activeMenu === 'platform'}
								onClick={() => setActiveMenu((cur) => (cur === 'platform' ? null : 'platform'))}
								className={`group inline-flex h-10 items-center justify-center rounded-md px-4 py-2 text-sm font-medium transition-colors text-white/80 hover:text-white hover:bg-white/5 ${
									activeMenu === 'platform' ? 'bg-white/10 text-white' : 'bg-transparent'
								}`}
							>
								Platform
								<ChevronDown
									className={`relative top-[1px] ml-1 h-3 w-3 transition duration-200 ${activeMenu === 'platform' ? 'rotate-180' : ''}`}
									aria-hidden="true"
								/>
							</button>
							{activeMenu === 'platform' && (
								<div className="absolute left-0 top-full pt-1.5 z-50">
									<div className="flex flex-col bg-[#160208]/95 backdrop-blur-2xl border border-white/10 shadow-[0_10px_40px_-10px_rgba(255,77,109,0.28)] w-[400px] rounded-xl overflow-hidden">
										<ul className="grid gap-2 p-4">
											{productLinks.map((item, i) => (
												<li key={i}>
													<ListItem {...item} onClick={() => setActiveMenu(null)} />
												</li>
											))}
										</ul>
										<div className="p-4 bg-gradient-to-r from-red-500/15 to-transparent border-t border-white/5 group/cta cursor-pointer transition-colors hover:from-red-500/25">
											<Link href="/player" onClick={() => setActiveMenu(null)} className="flex items-center justify-between">
												<div className="flex flex-col">
													<span className="text-white font-medium text-sm">Ready to experience the engine?</span>
													<span className="text-rose-300 text-xs font-semibold mt-0.5">Launch Player</span>
												</div>
												<div className="w-8 h-8 rounded-full bg-red-500/20 flex items-center justify-center group-hover/cta:bg-red-600 transition-colors">
													<ChevronRight className="w-4 h-4 text-rose-300 group-hover/cta:text-white transition-colors" />
												</div>
											</Link>
										</div>
									</div>
								</div>
							)}
						</div>

						<div
							className="relative"
							onMouseEnter={() => setActiveMenu('resources')}
							onMouseLeave={() => setActiveMenu((cur) => (cur === 'resources' ? null : cur))}
						>
							<button
								type="button"
								aria-expanded={activeMenu === 'resources'}
								onClick={() => setActiveMenu((cur) => (cur === 'resources' ? null : 'resources'))}
								className={`group inline-flex h-10 items-center justify-center rounded-md px-4 py-2 text-sm font-medium transition-colors text-white/80 hover:text-white hover:bg-white/5 ${
									activeMenu === 'resources' ? 'bg-white/10 text-white' : 'bg-transparent'
								}`}
							>
								Resources
								<ChevronDown
									className={`relative top-[1px] ml-1 h-3 w-3 transition duration-200 ${activeMenu === 'resources' ? 'rotate-180' : ''}`}
									aria-hidden="true"
								/>
							</button>
							{activeMenu === 'resources' && (
								<div className="absolute left-0 top-full pt-1.5 z-50">
									<div className="grid w-[500px] grid-cols-2 bg-[#160208]/95 backdrop-blur-2xl border border-white/10 shadow-[0_10px_40px_-10px_rgba(255,77,109,0.28)] rounded-xl overflow-hidden">
										<ul className="p-4 space-y-2">
											{companyLinks.map((item, i) => (
												<li key={i}>
													<ListItem {...item} onClick={() => setActiveMenu(null)} />
												</li>
											))}
										</ul>
										<ul className="p-4 space-y-1 bg-white/[0.02] border-l border-white/5">
											{companyLinks2.map((item, i) => (
												<li key={i}>
													<Link
														href={item.href}
														onClick={() => setActiveMenu(null)}
														className="flex p-3 hover:bg-red-500/10 text-white/70 hover:text-white rounded-lg items-center gap-3 transition-colors group cursor-pointer"
													>
														<item.icon className="size-4 text-white/50 group-hover:text-[#ff4d6d] transition-colors" />
														<span className="font-medium text-sm">{item.title}</span>
													</Link>
												</li>
											))}
										</ul>
									</div>
								</div>
							)}
						</div>

						<Link
							href="https://github.com/CodeWithBasu/RhythmX"
							target="_blank"
							rel="noreferrer"
							className="bg-transparent px-4 py-2 text-sm font-medium text-white/80 hover:text-white hover:bg-white/5 rounded-md transition-colors cursor-pointer"
						>
							GitHub
						</Link>
					</div>
				</div>

				<div className="hidden items-center gap-2 md:flex">
					{user ? (
						<ProfileDropdown className="ml-2" />
					) : (
						<>
							<Link href="/signin" className="relative group px-4 py-2 text-sm font-medium text-white/80 hover:text-white transition-colors">
								<span>Sign In</span>
								<span className="absolute bottom-1 left-4 right-4 h-[2px] bg-[#ff4d6d] scale-x-0 group-hover:scale-x-100 transition-transform origin-center duration-300 rounded-full"></span>
							</Link>

							<Link href="/signup" className="relative inline-flex h-9 overflow-hidden rounded-full p-[1px] focus:outline-none hover:scale-105 transition-transform duration-300 shadow-[0_0_15px_rgba(255,77,109,0.25)] hover:shadow-[0_0_25px_rgba(255,77,109,0.45)]">
								<span className="absolute inset-[-1000%] animate-[spin_2s_linear_infinite] bg-[conic-gradient(from_90deg_at_50%_50%,#120105_0%,#ff4d6d_50%,#120105_100%)]" />
								<span className="inline-flex h-full w-full cursor-pointer items-center justify-center rounded-full bg-[#1a0309] px-5 py-1 text-sm font-medium text-white backdrop-blur-3xl transition-colors hover:bg-white/5">
									Sign Up
								</span>
							</Link>
						</>
					)}

					<div className="w-px h-5 bg-white/10 mx-2"></div>

					<Link
						href="/player"
						className="inline-flex h-10 items-center justify-center rounded-md px-4 py-2 text-sm bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white font-semibold tracking-wide transition-all shadow-[0_0_15px_rgba(220,38,38,0.4)]"
					>
						Launch Player
					</Link>
				</div>

				<button
					type="button"
					onClick={() => setOpen(!open)}
					className="inline-flex h-10 w-10 items-center justify-center rounded-md md:hidden text-white hover:bg-white/10 transition-colors"
					aria-expanded={open}
					aria-controls="mobile-menu"
					aria-label="Toggle menu"
				>
					{open ? <X className="size-6" /> : <Menu className="size-6" />}
				</button>
			</nav>

			<MobileMenu open={open} className="flex flex-col justify-between gap-6 overflow-y-auto bg-[#120105] border-t border-white/10 pt-6 px-4 pb-10">
				<div className="flex w-full flex-col gap-y-4">
					<span className="text-xs font-bold text-white/40 uppercase tracking-widest pl-2">Platform</span>
					{productLinks.map((link) => (
						<ListItem key={link.title} {...link} onClick={() => setOpen(false)} />
					))}
					<div className="h-px bg-white/10 my-2" />
					<span className="text-xs font-bold text-white/40 uppercase tracking-widest pl-2">Resources</span>
					{companyLinks.map((link) => (
						<ListItem key={link.title} {...link} onClick={() => setOpen(false)} />
					))}
					{companyLinks2.map((link) => (
						<ListItem key={link.title} {...link} onClick={() => setOpen(false)} />
					))}
				</div>
				<div className="flex flex-col gap-3 mt-8">
					{user ? (
						<div className="flex flex-col gap-2">
							<Link
								href="/settings"
								onClick={() => setOpen(false)}
								className="inline-flex h-10 items-center justify-center rounded-md px-4 py-2 text-sm font-medium border w-full border-white/15 bg-white/[0.04] text-white hover:bg-white/10 transition-colors"
							>
								<Settings className="w-4 h-4 mr-2" /> Settings ({user.displayName || user.email || 'Account'})
							</Link>
							<button
								type="button"
								onClick={() => { logout(); setOpen(false); }}
								className="inline-flex h-10 items-center justify-center rounded-md px-4 py-2 text-sm font-medium border w-full border-red-500/30 text-red-400 hover:bg-red-500/10 hover:text-red-300 transition-colors"
							>
								<LogOut className="w-4 h-4 mr-2" /> Log Out
							</button>
						</div>
					) : (
						<div className="grid grid-cols-2 gap-3">
							<Link
								href="/signin"
								onClick={() => setOpen(false)}
								className="inline-flex h-10 items-center justify-center rounded-md px-4 py-2 text-sm font-medium border w-full border-white/20 bg-transparent text-white hover:bg-white/5 transition-colors"
							>
								Sign In
							</Link>
							<Link href="/signup" onClick={() => setOpen(false)} className="relative inline-flex h-10 w-full overflow-hidden rounded-md p-[1px] focus:outline-none hover:scale-[1.02] transition-transform duration-300">
								<span className="absolute inset-[-1000%] animate-[spin_2s_linear_infinite] bg-[conic-gradient(from_90deg_at_50%_50%,#120105_0%,#ff4d6d_50%,#120105_100%)]" />
								<span className="inline-flex h-full w-full cursor-pointer items-center justify-center rounded-md bg-[#1a0309] px-3 py-1 text-sm font-medium text-white backdrop-blur-3xl transition-colors hover:bg-[#2a0610]">
									Sign Up
								</span>
							</Link>
						</div>
					)}
					<Link
						href="/player"
						onClick={() => setOpen(false)}
						className="inline-flex h-10 items-center justify-center rounded-md px-4 py-2 text-sm font-medium w-full bg-gradient-to-r from-red-600 to-rose-500 hover:brightness-110 text-white mt-1 shadow-[0_0_15px_rgba(220,38,38,0.4)] transition-all"
					>
						Launch Player
					</Link>
				</div>
			</MobileMenu>
		</header>
	);
}

type MobileMenuProps = React.ComponentProps<'div'> & {
	open: boolean;
};

function MobileMenu({ open, children, className = '', ...props }: MobileMenuProps) {
	if (!open || typeof window === 'undefined') return null;

	return createPortal(
		<div
			id="mobile-menu"
			className="fixed top-16 right-0 bottom-0 left-0 z-40 flex flex-col overflow-hidden md:hidden animate-in fade-in slide-in-from-top-2 duration-300"
		>
			<div className={`size-full ${className}`.trim()} {...props}>
				{children}
			</div>
		</div>,
		document.body,
	);
}

const ListItem = React.forwardRef<React.ElementRef<typeof Link>, React.ComponentPropsWithoutRef<typeof Link> & LinkItem>(({
	title,
	description,
	icon: Icon,
	className = '',
	href,
	...props
}, ref) => {
	const isExternal = typeof href === 'string' && href.startsWith('http');
	return (
		<Link
			ref={ref}
			href={href}
			target={isExternal ? '_blank' : undefined}
			rel={isExternal ? 'noreferrer' : undefined}
			className={`w-full flex flex-row gap-4 hover:bg-red-500/10 rounded-lg p-3 transition-colors group cursor-pointer ${className}`.trim()}
			{...props}
		>
			<div className="bg-white/5 border border-white/10 flex aspect-square size-12 items-center justify-center rounded-xl shadow-sm group-hover:bg-red-600 group-hover:border-red-500 group-hover:shadow-[0_0_15px_rgba(220,38,38,0.4)] transition-all duration-300">
				<Icon className="text-white/70 group-hover:text-white size-5 transition-colors" />
			</div>
			<div className="flex flex-col items-start justify-center flex-1">
				<span className="font-semibold text-white/90 group-hover:text-white transition-colors">{title}</span>
				{description && <span className="text-white/40 text-xs mt-1 line-clamp-1">{description}</span>}
			</div>
		</Link>
	);
});
ListItem.displayName = "ListItem";

const productLinks: LinkItem[] = [
	{ title: 'Web Player', href: '/player', description: 'Launch the browser visualizer', icon: PlayCircle },
	{ title: 'Android App', href: 'https://github.com/CodeWithBasu/RhythmX/releases', description: 'Download the native APK', icon: Smartphone },
	{ title: 'Sonic Engine', href: '/player', description: '8D Audio & Equalizer', icon: AudioWaveform },
	{ title: 'Party Mode', href: '/player', description: 'Sync across multiple devices', icon: Wifi },
];

const companyLinks: LinkItem[] = [
	{ title: 'Source Code', href: 'https://github.com/CodeWithBasu/RhythmX', description: 'View the open-source repository', icon: Github },
	{ title: 'Documentation', href: 'https://github.com/CodeWithBasu/RhythmX#readme', description: 'Learn how to self-host RhythmX', icon: FileText },
];

const companyLinks2: LinkItem[] = [
	{ title: 'Terms of Service', href: '/terms', icon: MessageSquare },
	{ title: 'Privacy Policy', href: '/privacy', icon: Shield },
	{ title: 'Support & Feedback', href: '/support', icon: HelpCircle },
];

function useScroll(threshold: number) {
	const [scrolled, setScrolled] = React.useState(false);

	const onScroll = React.useCallback(() => {
		setScrolled(window.scrollY > threshold);
	}, [threshold]);

	React.useEffect(() => {
		window.addEventListener('scroll', onScroll);
		return () => window.removeEventListener('scroll', onScroll);
	}, [onScroll]);

	React.useEffect(() => {
		onScroll();
	}, [onScroll]);

	return scrolled;
}
