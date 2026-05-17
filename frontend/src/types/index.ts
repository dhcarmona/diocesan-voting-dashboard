export interface Gathering {
  id: number;
  name: string;
  date: string;
  status: 'SETUP' | 'CHECK_IN' | 'IN_SESSION' | 'CLOSED';
  attendanceQuorumPct: number;
}

export interface GatheringVoter {
  id: number;
  fullName: string;
  token: string;
  backupCode: string;
  present: boolean;
}

export interface VoterSummaryResponse {
  id: number;
  fullName: string;
  token: string;
  present: boolean;
}

export type TieBehavior = 'STRICT_MAJORITY' | 'CHAIR_CASTING_VOTE' | 'FORCE_REVOTE' | 'TABLE_MOTION';

export interface VotingOption {
  id: number;
  label: string;
  sequence: number;
  isAffirmative: boolean;
  color?: string;
}

export interface VotingItem {
  id: number;
  sequence: number;
  type: 'RESOLUTION' | 'POSITION';
  title: string;
  bodyText?: string;
  status: 'PENDING' | 'OPEN' | 'CLOSED';
  approvalThresholdPct?: number;
  approvalDenominator?: 'VOTES_CAST' | 'MEMBERS_PRESENT';
  tieBehavior?: TieBehavior;
  options: VotingOption[];
}

export interface OptionCount {
  optionId: number;
  label: string;
  voteCount: number;
  percentage: number;
  isAffirmative: boolean;
  color?: string;
}

export interface VotingItemResult {
  itemId: number;
  type: 'RESOLUTION' | 'POSITION';
  title: string;
  bodyText?: string;
  totalVotesCast: number;
  optionCounts: OptionCount[];
  passed: boolean | null;
  winnerOptionId: number | null;
  hasTie: boolean;
  tieBehavior?: TieBehavior;
  declaredWinnerId?: number | null;
}

export interface QuorumStatus {
  registered: number;
  present: number;
  quorumPct: number;
  quorumReached: boolean;
}

export interface ProjectorState {
  gathering: Gathering;
  quorumStatus: QuorumStatus;
  currentOpenItem: VotingItem | null;
  lastClosedResult: VotingItemResult | null;
  closedResults: VotingItemResult[];
}

export interface GatheringEvent {
  type:
    | 'VOTER_CHECKED_IN'
    | 'VOTER_DEPARTED'
    | 'VOTER_RETURNED'
    | 'SESSION_OPENED'
    | 'SESSION_CLOSED'
    | 'ITEM_OPENED'
    | 'ITEM_CLOSED'
    | 'VOTE_RECEIVED'
    | 'RESULT_PINNED';
  gatheringId: number;
  payload: unknown;
}

export interface CreateVotingItemRequest {
  type: 'RESOLUTION' | 'POSITION';
  title: string;
  bodyText?: string;
  approvalThresholdPct?: number;
  approvalDenominator?: 'VOTES_CAST' | 'MEMBERS_PRESENT';
  tieBehavior?: TieBehavior;
  showLiveCounts?: boolean;
  options: { label: string; isAffirmative: boolean; color: string }[];
}

export interface AdminUser {
  username: string;
}
