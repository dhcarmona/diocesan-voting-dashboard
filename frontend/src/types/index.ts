export interface Gathering {
  id: number;
  name: string;
  date: string;
  status: 'SETUP' | 'OPEN' | 'CLOSED';
  quorumThreshold: number;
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
  present: boolean;
}

export interface VotingOption {
  id: number;
  text: string;
  isAffirmative: boolean;
}

export interface VotingItem {
  id: number;
  title: string;
  description: string;
  status: 'PENDING' | 'OPEN' | 'CLOSED';
  options: VotingOption[];
}

export interface OptionCount {
  optionId: number;
  text: string;
  isAffirmative: boolean;
  voteCount: number;
  percentage: number;
}

export interface VotingItemResult {
  itemId: number;
  title: string;
  totalVotes: number;
  counts: OptionCount[];
  passed: boolean;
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
    | 'VOTE_RECEIVED';
  gatheringId: number;
  payload: unknown;
}

export interface CreateVotingItemRequest {
  title: string;
  description: string;
  options: { text: string; isAffirmative: boolean }[];
}

export interface AdminUser {
  username: string;
}
